package com.test.billafriquepaymentsystem.Models.response;


import com.test.billafriquepaymentsystem.Models.Payment;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        String requestRef,
        String status,
        BigDecimal amount,
        String billerCode,
        String customerId,
        String message,
        Instant createdAt) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getRequestRef(),
                payment.getStatus().name(),
                payment.getAmount(),
                payment.getBillerCode(),
                payment.getCustomerId(),
                payment.getBillerMessage(),
                payment.getCreatedAt());
    }
}
