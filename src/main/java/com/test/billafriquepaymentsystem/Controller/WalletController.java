package com.test.billafriquepaymentsystem.Controller;

import com.test.billafriquepaymentsystem.Infrastructure.services.WalletService;
import com.test.billafriquepaymentsystem.utilities.ApiResponse;
import com.test.billafriquepaymentsystem.Models.response.BalanceResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wallets")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @GetMapping("/{id}/balance")
    public ResponseEntity<ApiResponse<BalanceResponse>> balance(@PathVariable Long id) {
        return ResponseEntity.status(200)
                .body(ApiResponse.success(200, "Balance retrieved", walletService.getBalance(id)));
    }
}
