package com.test.billafriquepaymentsystem.Models.response;

import com.test.billafriquepaymentsystem.Models.Wallet;

import java.math.BigDecimal;

public record BalanceResponse(Long walletId, String owner, BigDecimal balance) {

    public static BalanceResponse from(Wallet wallet) {
        return new BalanceResponse(wallet.getId(), wallet.getOwner(), wallet.getBalance());
    }
}
