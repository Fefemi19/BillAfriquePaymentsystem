package com.test.billafriquepaymentsystem.Infrastructure.repo;

import com.test.billafriquepaymentsystem.Models.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    List<LedgerEntry> findByPaymentId(Long paymentId);
}
