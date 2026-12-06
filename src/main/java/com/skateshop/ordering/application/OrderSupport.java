package com.skateshop.ordering.application;

import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.NotFoundException;
import com.skateshop.inventory.domain.StockLine;
import com.skateshop.ordering.domain.Order;
import com.skateshop.ordering.domain.Payment;
import com.skateshop.ordering.domain.PaymentStatus;
import com.skateshop.ordering.infra.OrderRepository;
import com.skateshop.ordering.infra.PaymentRepository;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Shared plumbing for order write services: locking, version checks, stock lines. */
@Component
class OrderSupport {

    private static final EnumSet<PaymentStatus> LIVE = EnumSet.of(PaymentStatus.PENDING, PaymentStatus.PROOF_SUBMITTED,
            PaymentStatus.VERIFIED);

    private final OrderRepository orders;
    private final PaymentRepository payments;

    OrderSupport(OrderRepository orders, PaymentRepository payments) {
        this.orders = orders;
        this.payments = payments;
    }

    /**
     * Loads with a row lock (SELECT … FOR UPDATE) so concurrent admin actions on the same order run one after the
     * other; the second then fails the state-machine check instead of double-applying side effects (T-04). The
     * expected version (from the admin's form) rejects actions taken on a stale screen.
     */
    Order lockForAdmin(String orderNumber, Long expectedVersion) {
        Order order = orders.lockByOrderNumber(orderNumber).orElseThrow(() -> new NotFoundException("order"));
        if (expectedVersion != null && order.getVersion() != expectedVersion) {
            throw new DomainException("error.order.stale");
        }
        return order;
    }

    Order lockForCustomer(String orderNumber, Long userId) {
        return orders.lockByOrderNumber(orderNumber)
                .filter(o -> o.belongsTo(userId))
                .orElseThrow(() -> new NotFoundException("order"));
    }

    Optional<Payment> livePayment(Order order) {
        return payments.findFirstByOrderIdAndStatusInOrderByIdDesc(order.getId(), LIVE);
    }

    static List<StockLine> stockLines(Order order) {
        return order.getItems().stream().map(i -> new StockLine(i.getVariantId(), i.getQuantity())).toList();
    }
}
