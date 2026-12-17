package com.test.billafriquepaymentsystem.Models.request;

import java.math.BigDecimal;

public record BillerPayRequest(String requestRef, String billerCode, String customerId, BigDecimal amount) {
}

