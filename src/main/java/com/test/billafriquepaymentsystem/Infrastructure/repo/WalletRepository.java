package com.test.billafriquepaymentsystem.Infrastructure.repo;

import com.test.billafriquepaymentsystem.Models.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    /**
     * Atomic debit. Returns 1 if the money was taken, 0 if the balance was too low.
     * The check and the subtraction happen in one SQL statement, so two
     * simultaneous payments can never overdraw the wallet.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Wallet w
               set w.balance = w.balance - :amount, w.version = w.version + 1
             where w.id = :walletId and w.balance >= :amount
            """)
    int debit(@Param("walletId") Long walletId, @Param("amount") BigDecimal amount);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Wallet w
               set w.balance = w.balance + :amount, w.version = w.version + 1
             where w.id = :walletId
            """)
    int credit(@Param("walletId") Long walletId, @Param("amount") BigDecimal amount);
}
