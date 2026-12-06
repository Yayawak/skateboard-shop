package com.skateshop.ordering.infra;

import com.skateshop.ordering.domain.Payment;
import com.skateshop.ordering.domain.PaymentStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findFirstByOrderIdAndStatusInOrderByIdDesc(Long orderId, Collection<PaymentStatus> statuses);

    List<Payment> findByOrderIdOrderByIdDesc(Long orderId);
}
