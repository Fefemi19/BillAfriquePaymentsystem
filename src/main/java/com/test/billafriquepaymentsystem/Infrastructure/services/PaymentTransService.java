package com.test.billafriquepaymentsystem.Infrastructure.services;

import com.test.billafriquepaymentsystem.Infrastructure.repo.LedgerEntryRepository;
import com.test.billafriquepaymentsystem.Infrastructure.repo.PaymentRepository;
import com.test.billafriquepaymentsystem.Infrastructure.repo.WalletRepository;
import com.test.billafriquepaymentsystem.Models.request.PayBillRequest;
import com.test.billafriquepaymentsystem.Models.LedgerEntry;
import com.test.billafriquepaymentsystem.Models.enums.LedgerType;
import com.test.billafriquepaymentsystem.Models.Payment;
import com.test.billafriquepaymentsystem.Models.enums.PaymentStatus;
import com.test.billafriquepaymentsystem.utilities.exception.InsufficientFundsException;
import com.test.billafriquepaymentsystem.utilities.exception.WalletNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentTransService {

    private final WalletRepository walletRepository;
    private final PaymentRepository paymentRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    /** Step 1: take the money and record a PENDING payment, all or nothing. */
    @Transactional
    public Payment startPayment(PayBillRequest request) {
        if (!walletRepository.existsById(request.walletId())) {
            throw new WalletNotFoundException(request.walletId());
        }
        if (walletRepository.debit(request.walletId(), request.amount()) == 0) {
            throw new InsufficientFundsException();
        }

        Payment payment = paymentRepository.save(Payment.builder()
                .requestRef(UUID.randomUUID().toString())
                .walletId(request.walletId())
                .billerCode(request.billerCode())
                .customerId(request.customerId())
                .amount(request.amount())
                .status(PaymentStatus.PENDING)
                .build());

        ledgerEntryRepository.save(LedgerEntry.builder()
                .walletId(payment.getWalletId())
                .paymentId(payment.getId())
                .type(LedgerType.DEBIT)
                .amount(payment.getAmount())
                .build());

        return payment;
    }

    /** Biller delivered. Keep the debit. Does nothing if already settled. */
    @Transactional
    public void markSuccess(Long paymentId, String message) {
        paymentRepository.transition(paymentId, PaymentStatus.PENDING, PaymentStatus.SUCCESS, message, Instant.now());
    }

    /** Biller refused. Refund exactly once: only the call that wins the transition refunds. */
    @Transactional
    public void markFailed(Long paymentId, String message) {
        int changed = paymentRepository.transition(
                paymentId, PaymentStatus.PENDING, PaymentStatus.FAILED, message, Instant.now());
        if (changed == 0) {
            return; // already settled by someone else, so no second refund
        }

        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        walletRepository.credit(payment.getWalletId(), payment.getAmount());
        ledgerEntryRepository.save(LedgerEntry.builder()
                .walletId(payment.getWalletId())
                .paymentId(payment.getId())
                .type(LedgerType.REFUND)
                .amount(payment.getAmount())
                .build());
    }
}
