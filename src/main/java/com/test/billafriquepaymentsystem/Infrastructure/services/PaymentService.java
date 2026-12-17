package com.test.billafriquepaymentsystem.Infrastructure.services;

import com.test.billafriquepaymentsystem.Infrastructure.repo.PaymentRepository;
import com.test.billafriquepaymentsystem.Models.enums.BillerOutcome;
import com.test.billafriquepaymentsystem.Models.request.BillerPayRequest;
import com.test.billafriquepaymentsystem.Models.request.PayBillRequest;
import com.test.billafriquepaymentsystem.Models.response.PaymentResponse;
import com.test.billafriquepaymentsystem.Models.Payment;
import com.test.billafriquepaymentsystem.Models.enums.PaymentStatus;
import com.test.billafriquepaymentsystem.utilities.exception.PaymentNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class PaymentService {

    /** A biller 404 only counts as "never received" after this long. */
    private static final Duration NOT_FOUND_GRACE = Duration.ofMinutes(10);

    private final PaymentTransService transService;
    private final PaymentRepository paymentRepository;
    private final BillerClient billerClient;

    // Deliberately NOT @Transactional: the biller call must run outside any DB transaction.
    public PaymentResponse pay(PayBillRequest request) {
        Payment payment = transService.startPayment(request);

        BillerResult result = billerClient.pay(new BillerPayRequest(
                payment.getRequestRef(), payment.getBillerCode(),
                payment.getCustomerId(), payment.getAmount()));

        return settle(payment, result);
    }

    public PaymentResponse getPayment(String requestRef) {
        Payment payment = paymentRepository.findByRequestRef(requestRef)
                .orElseThrow(() -> new PaymentNotFoundException(requestRef));

        if (payment.getStatus() == PaymentStatus.PENDING) {
            return settle(payment, billerClient.check(requestRef));
        }
        return PaymentResponse.from(payment);
    }

    /** Also used by the reconciler in batch 4. */
    public PaymentResponse settle(Payment payment, BillerResult result) {
        apply(payment, result);
        Payment latest = paymentRepository.findById(payment.getId()).orElseThrow();
        return PaymentResponse.from(latest);
    }

    private void apply(Payment payment, BillerResult result) {
        switch (result.outcome()) {
            case SUCCESS -> transService.markSuccess(payment.getId(), result.message());
            case FAILED, INVALID -> transService.markFailed(payment.getId(), result.message());
            case DUPLICATE -> {
                // The biller already has it. Ask for the real status instead of treating it as an error.
                BillerResult real = billerClient.check(payment.getRequestRef());
                if (real.outcome() != BillerOutcome.DUPLICATE) {
                    apply(payment, real);
                }
            }
            case NOT_FOUND -> {
                // A 404 can be a timing lag, so refund only once the payment is old enough.
                if (Duration.between(payment.getCreatedAt(), Instant.now()).compareTo(NOT_FOUND_GRACE) > 0) {
                    transService.markFailed(payment.getId(), "Biller never received the payment");
                }
            }
            case PENDING, UNKNOWN -> {
                // Not settled. Money stays held and we re-check later. Never refund on a guess.
            }
        }
    }
}
