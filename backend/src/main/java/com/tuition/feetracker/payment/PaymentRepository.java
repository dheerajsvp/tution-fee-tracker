package com.tuition.feetracker.payment;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @Query("select sum(p.amount) from Payment p where p.due.id = :dueId")
    BigDecimal sumByDueId(@Param("dueId") Long dueId);

    /** Total paid up to and including one payment (ids grow over time), used for receipts. */
    @Query("select sum(p.amount) from Payment p where p.due.id = :dueId and p.id <= :paymentId")
    BigDecimal sumByDueIdUpToPayment(@Param("dueId") Long dueId, @Param("paymentId") Long paymentId);

    /** Loads a payment with its due, student and batch in one query (for the receipt). */
    @Query("select p from Payment p join fetch p.due d join fetch d.student join fetch d.batch where p.id = :id")
    Optional<Payment> findWithDetailsById(@Param("id") Long id);

    /** The payments of many dues in ONE query, oldest first (used by the fee history). */
    @Query("select p from Payment p join fetch p.due where p.due.id in :dueIds order by p.paidOn, p.id")
    List<Payment> findByDueIdIn(@Param("dueIds") Collection<Long> dueIds);

    /** SUM returns null when there are no rows, which here simply means "nothing paid". */
    default BigDecimal totalPaid(Long dueId) {
        BigDecimal sum = sumByDueId(dueId);
        return sum == null ? BigDecimal.ZERO : sum;
    }

    default BigDecimal totalPaidUpTo(Long dueId, Long paymentId) {
        BigDecimal sum = sumByDueIdUpToPayment(dueId, paymentId);
        return sum == null ? BigDecimal.ZERO : sum;
    }
}
