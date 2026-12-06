package com.skateshop.ordering.domain;

public enum PaymentStatus {
    PENDING,
    PROOF_SUBMITTED,
    VERIFIED,
    REJECTED,
    CANCELLED;

    public String labelKey() {
        return "payment.status." + name();
    }
}
