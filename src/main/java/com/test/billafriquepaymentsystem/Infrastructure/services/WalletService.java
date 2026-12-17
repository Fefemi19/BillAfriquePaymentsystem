package com.test.billafriquepaymentsystem.Infrastructure.services;

import com.test.billafriquepaymentsystem.Infrastructure.repo.WalletRepository;
import com.test.billafriquepaymentsystem.Models.response.BalanceResponse;
import com.test.billafriquepaymentsystem.utilities.exception.WalletNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;

    public BalanceResponse getBalance(Long walletId) {
        return walletRepository.findById(walletId)
                .map(BalanceResponse::from)
                .orElseThrow(() -> new WalletNotFoundException(walletId));
    }
}
