package com.test.billafriquepaymentsystem.utilities.exception;

import org.springframework.http.HttpStatus;

public class PaymentNotFoundException extends ApiException {
  public PaymentNotFoundException(String requestRef) {
    super(HttpStatus.NOT_FOUND, "Payment not found: " + requestRef);
  }
}
