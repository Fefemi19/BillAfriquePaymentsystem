package com.test.billafriquepaymentsystem.Infrastructure.services;

import com.test.billafriquepaymentsystem.Infrastructure.repo.PaymentRepository;
import com.test.billafriquepaymentsystem.Models.Payment;
import com.test.billafriquepaymentsystem.Models.enums.PaymentStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentReconciler {

    private final PaymentRepository paymentRepository;
    private final BillerClient billerClient;
    private final PaymentService paymentService;

    @Scheduled(
            fixedDelayString = "${reconciler.interval-ms:10000}",
            initialDelayString = "${reconciler.interval-ms:10000}")
    public void reconcile() {
        for (Payment payment : paymentRepository.findByStatus(PaymentStatus.PENDING)) {
            try {
                paymentService.settle(payment, billerClient.check(payment.getRequestRef()));
            } catch (Exception e) {
                // One bad payment must not stop the others. It is retried on the next run.
                log.warn("Could not reconcile {}: {}", payment.getRequestRef(), e.toString());
            }
        }
    }
}
