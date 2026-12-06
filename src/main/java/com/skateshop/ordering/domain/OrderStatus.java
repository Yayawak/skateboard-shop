package com.skateshop.ordering.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Order state machine — the single source of truth for docs/04 §1 (BR-06). */
public enum OrderStatus {
    PENDING_PAYMENT,
    PAYMENT_REVIEW,
    PAID,
    PROCESSING,
    SHIPPED,
    COMPLETED,
    CANCELLED,
    EXPIRED;

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            PENDING_PAYMENT, EnumSet.of(PAYMENT_REVIEW, CANCELLED, EXPIRED),
            PAYMENT_REVIEW, EnumSet.of(PENDING_PAYMENT, PAID, CANCELLED),
            PAID, EnumSet.of(PROCESSING, CANCELLED),
            PROCESSING, EnumSet.of(SHIPPED, CANCELLED),
            SHIPPED, EnumSet.of(COMPLETED),
            COMPLETED, EnumSet.noneOf(OrderStatus.class),
            CANCELLED, EnumSet.noneOf(OrderStatus.class),
            EXPIRED, EnumSet.noneOf(OrderStatus.class));

    public boolean canTransitionTo(OrderStatus target) {
        return ALLOWED.get(this).contains(target);
    }

    public Set<OrderStatus> allowedTargets() {
        return ALLOWED.get(this);
    }

    /** Stock has left the shelf (reservation committed). Cancelling now means restock, not release. */
    public boolean isStockCommitted() {
        return this == PAID || this == PROCESSING || this == SHIPPED || this == COMPLETED;
    }

    public boolean isTerminal() {
        return ALLOWED.get(this).isEmpty();
    }

    /** BR-07: customers may cancel only before payment is verified. */
    public boolean isCustomerCancellable() {
        return this == PENDING_PAYMENT || this == PAYMENT_REVIEW;
    }

    public boolean isAdminCancellable() {
        return canTransitionTo(CANCELLED);
    }

    /** Customer-facing timeline step 1..5 (0 for cancelled/expired). See docs/04 §4. */
    public int timelineStep() {
        return switch (this) {
            case PENDING_PAYMENT -> 1;
            case PAYMENT_REVIEW -> 2;
            case PAID, PROCESSING -> 3;
            case SHIPPED -> 4;
            case COMPLETED -> 5;
            case CANCELLED, EXPIRED -> 0;
        };
    }

    /** Message key for the Thai label. */
    public String labelKey() {
        return "order.status." + name();
    }
}
