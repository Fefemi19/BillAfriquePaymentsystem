package com.test.billafriquepaymentsystem.utilities.exception;

import org.springframework.http.HttpStatus;

public class WalletNotFoundException extends ApiException {
    public WalletNotFoundException(Long walletId) {
        super(HttpStatus.NOT_FOUND, "Wallet not found: " + walletId);
    }
}
