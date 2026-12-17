package com.test.billafriquepaymentsystem.Infrastructure.repo;

import com.test.billafriquepaymentsystem.Models.Payment;
import com.test.billafriquepaymentsystem.Models.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByRequestRef(String requestRef);

    List<Payment> findByStatus(PaymentStatus status);

    /**
     * Moves a payment from one status to another only if it is still in the
     * expected status. Returns 1 if this call made the change, 0 if somebody
     * else already did. This is what makes refunds safe: only the call that
     * gets 1 back is allowed to refund.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Payment p
               set p.status = :next, p.billerMessage = :message, p.updatedAt = :now
             where p.id = :paymentId and p.status = :expected
            """)
    int transition(@Param("paymentId") Long paymentId,
                   @Param("expected") PaymentStatus expected,
                   @Param("next") PaymentStatus next,
                   @Param("message") String message,
                   @Param("now") Instant now);
}
