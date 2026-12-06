package com.skateshop.ordering.infra;

import com.skateshop.ordering.domain.Order;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByOrderNumber(String orderNumber);

    Optional<Order> findByOrderNumberAndUserId(String orderNumber, Long userId);

    Optional<Order> findByCheckoutToken(UUID checkoutToken);

    boolean existsByOrderNumber(String orderNumber);

    Page<Order> findByUserIdOrderByPlacedAtDesc(Long userId, Pageable pageable);

    /** Serializes state changes on one order (two admins clicking at once). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.orderNumber = :orderNumber")
    Optional<Order> lockByOrderNumber(String orderNumber);

    @Query("""
            select o from CustomerOrder o
            where o.userId = :userId and o.status = com.skateshop.ordering.domain.OrderStatus.PENDING_PAYMENT
            order by o.placedAt desc
            """)
    List<Order> findPendingPayment(Long userId, Pageable pageable);

    /** UC-30: overdue unpaid orders, locked and skipped by other workers (FOR UPDATE SKIP LOCKED). */
    @Query(value = """
            SELECT id FROM orders
             WHERE status = 'PENDING_PAYMENT' AND payment_due_at <= :now
             ORDER BY payment_due_at
             LIMIT :limit
             FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<Long> lockOverdueIds(Instant now, int limit);
}
