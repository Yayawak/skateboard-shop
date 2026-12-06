package com.skateshop.ordering.domain;

import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.IllegalStateTransitionException;
import com.skateshop.common.money.Money;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;

/**
 * Aggregate root. Status is private and only changes through the intention-revealing methods below, each of which
 * checks the state machine and appends to the history (BR-06, FR-ORD-10). Side effects on stock and payment are
 * orchestrated by application services, which decide release vs restock from the status returned by
 * {@link #cancel}.
 */
@Entity(name = "CustomerOrder")
@Table(name = "orders")
public class Order {

    public static final String SYSTEM = "system";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true)
    private String orderNumber;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false)
    private Money subtotal;

    @Column(name = "shipping_fee", nullable = false)
    private Money shippingFee;

    @Column(name = "total_amount", nullable = false)
    private Money total;

    @Embedded
    private AddressSnapshot shippingAddress;

    @Column(name = "checkout_token", nullable = false, unique = true)
    private UUID checkoutToken;

    @Column(name = "payment_due_at")
    private Instant paymentDueAt;

    @Column(name = "placed_at", nullable = false)
    private Instant placedAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("id ASC")
    @BatchSize(size = 50)
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    @OrderBy("createdAt ASC, id ASC")
    @BatchSize(size = 50)
    private List<OrderStatusHistory> history = new ArrayList<>();

    protected Order() {}

    /** UC-08: creates the order in PENDING_PAYMENT. Stock must already be reserved by the caller. */
    public static Order place(String orderNumber, Long userId, List<OrderItem> items, Money shippingFee,
                              AddressSnapshot address, UUID checkoutToken, Instant now, Duration paymentWindow,
                              String actor) {
        if (items.isEmpty()) {
            throw new DomainException("error.cart.empty");
        }
        Order order = new Order();
        order.orderNumber = orderNumber;
        order.userId = userId;
        order.shippingAddress = address;
        order.checkoutToken = checkoutToken;
        order.placedAt = now;
        order.paymentDueAt = now.plus(paymentWindow);
        for (OrderItem item : items) {
            item.attachTo(order);
            order.items.add(item);
        }
        order.subtotal = items.stream().map(OrderItem::getLineTotal).reduce(Money.ZERO, Money::plus);
        order.shippingFee = shippingFee;
        order.total = order.subtotal.plus(shippingFee);
        order.status = OrderStatus.PENDING_PAYMENT;
        order.history.add(new OrderStatusHistory(order, null, OrderStatus.PENDING_PAYMENT, actor, null, now));
        return order;
    }

    /** UC-09 */
    public void submitPaymentProof(Instant now, String actor) {
        if (status == OrderStatus.PENDING_PAYMENT && isPaymentOverdue(now)) {
            throw new DomainException("error.payment.windowClosed");
        }
        transitionTo(OrderStatus.PAYMENT_REVIEW, now, actor, null);
    }

    /** UC-22 verify */
    public void markPaid(Instant now, String actor) {
        transitionTo(OrderStatus.PAID, now, actor, null);
        paymentDueAt = null;
    }

    /** UC-22 reject — customer gets a fresh payment window (BR-10). */
    public void rejectPayment(String reason, Instant now, Duration paymentWindow, String actor) {
        transitionTo(OrderStatus.PENDING_PAYMENT, now, actor, reason);
        paymentDueAt = now.plus(paymentWindow);
    }

    /** UC-23 */
    public void startProcessing(Instant now, String actor) {
        transitionTo(OrderStatus.PROCESSING, now, actor, null);
    }

    /** UC-24 */
    public void markShipped(Instant now, String actor, String note) {
        transitionTo(OrderStatus.SHIPPED, now, actor, note);
    }

    /** UC-25 */
    public void complete(Instant now, String actor) {
        transitionTo(OrderStatus.COMPLETED, now, actor, null);
    }

    /**
     * UC-11 / UC-26. Returns the status before cancelling so the caller can release (not yet committed) or restock
     * (already committed) inventory.
     */
    public OrderStatus cancel(Instant now, String actor, String reason) {
        OrderStatus previous = status;
        transitionTo(OrderStatus.CANCELLED, now, actor, reason);
        paymentDueAt = null;
        return previous;
    }

    /** UC-30 */
    public void expire(Instant now) {
        if (!isPaymentOverdue(now)) {
            throw new DomainException("error.order.notOverdue");
        }
        transitionTo(OrderStatus.EXPIRED, now, SYSTEM, null);
        paymentDueAt = null;
    }

    /** Note without a status change, e.g. tracking number corrected. */
    public void addNote(String note, Instant now, String actor) {
        history.add(new OrderStatusHistory(this, status, status, actor, note, now));
    }

    public boolean isPaymentOverdue(Instant now) {
        return status == OrderStatus.PENDING_PAYMENT && paymentDueAt != null && !now.isBefore(paymentDueAt);
    }

    public boolean belongsTo(Long userId) {
        return this.userId.equals(userId);
    }

    private void transitionTo(OrderStatus target, Instant now, String actor, String note) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalStateTransitionException(status, target);
        }
        history.add(new OrderStatusHistory(this, status, target, actor, note, now));
        status = target;
    }

    public Long getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public Long getUserId() {
        return userId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Money getSubtotal() {
        return subtotal;
    }

    public Money getShippingFee() {
        return shippingFee;
    }

    public Money getTotal() {
        return total;
    }

    public AddressSnapshot getShippingAddress() {
        return shippingAddress;
    }

    public UUID getCheckoutToken() {
        return checkoutToken;
    }

    public Instant getPaymentDueAt() {
        return paymentDueAt;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    public long getVersion() {
        return version;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public List<OrderStatusHistory> getHistory() {
        return Collections.unmodifiableList(history);
    }
}
