package com.skateshop.ordering.domain;

import com.skateshop.common.error.IllegalStateTransitionException;
import com.skateshop.common.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Bank-transfer payment attempt (docs/04 §2). A rejected attempt is kept for audit and a new PENDING row is created,
 * so the slip history is never overwritten.
 */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @Column(nullable = false)
    private String method = "BANK_TRANSFER";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Column(name = "amount_due", nullable = false)
    private Money amountDue;

    @Column(name = "amount_declared")
    private Money amountDeclared;

    @Column(name = "transferred_at")
    private Instant transferredAt;

    @Column(name = "proof_key")
    private String proofKey;

    @Column(name = "reject_reason")
    private String rejectReason;

    @Column(name = "verified_by")
    private Long verifiedBy;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Payment() {}

    public static Payment pending(Order order, Instant now) {
        Payment p = new Payment();
        p.order = order;
        p.status = PaymentStatus.PENDING;
        p.amountDue = order.getTotal();
        p.createdAt = now;
        return p;
    }

    public void submitProof(String proofKey, Money amountDeclared, Instant transferredAt) {
        require(PaymentStatus.PENDING, PaymentStatus.PROOF_SUBMITTED);
        this.proofKey = proofKey;
        this.amountDeclared = amountDeclared;
        this.transferredAt = transferredAt;
        this.status = PaymentStatus.PROOF_SUBMITTED;
    }

    public void verify(Long adminId, Instant now) {
        require(PaymentStatus.PROOF_SUBMITTED, PaymentStatus.VERIFIED);
        this.status = PaymentStatus.VERIFIED;
        this.verifiedBy = adminId;
        this.verifiedAt = now;
    }

    public void reject(String reason, Long adminId, Instant now) {
        require(PaymentStatus.PROOF_SUBMITTED, PaymentStatus.REJECTED);
        this.status = PaymentStatus.REJECTED;
        this.rejectReason = reason;
        this.verifiedBy = adminId;
        this.verifiedAt = now;
    }

    /** Order cancelled/expired before verification. Verified payments stay verified (refund is manual, BR-07). */
    public void cancelIfOpen() {
        if (status == PaymentStatus.PENDING || status == PaymentStatus.PROOF_SUBMITTED) {
            status = PaymentStatus.CANCELLED;
        }
    }

    /** Declared amount differs from what was due — highlighted for the admin. */
    public boolean amountMismatch() {
        return amountDeclared != null && amountDeclared.compareTo(amountDue) != 0;
    }

    private void require(PaymentStatus expected, PaymentStatus target) {
        if (status != expected) {
            throw new IllegalStateTransitionException(status, target);
        }
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public String getMethod() {
        return method;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public Money getAmountDue() {
        return amountDue;
    }

    public Money getAmountDeclared() {
        return amountDeclared;
    }

    public Instant getTransferredAt() {
        return transferredAt;
    }

    public String getProofKey() {
        return proofKey;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public Long getVerifiedBy() {
        return verifiedBy;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
