package com.skateshop.inventory.domain;

import com.skateshop.common.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Append-only audit row. Never updated or deleted. */
@Entity
@Table(name = "inventory_movements")
public class InventoryMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "variant_id", nullable = false)
    private Long variantId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MovementType type;

    @Column(name = "quantity_delta", nullable = false)
    private int quantityDelta;

    @Column(name = "on_hand_after", nullable = false)
    private int onHandAfter;

    @Column(name = "unit_cost")
    private Money unitCost;

    private String reference;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected InventoryMovement() {}

    public InventoryMovement(Long variantId, MovementType type, int quantityDelta, int onHandAfter, Money unitCost,
                             String reference, Long createdBy, Instant createdAt) {
        this.variantId = variantId;
        this.type = type;
        this.quantityDelta = quantityDelta;
        this.onHandAfter = onHandAfter;
        this.unitCost = unitCost;
        this.reference = reference;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getVariantId() {
        return variantId;
    }

    public MovementType getType() {
        return type;
    }

    public int getQuantityDelta() {
        return quantityDelta;
    }

    public int getOnHandAfter() {
        return onHandAfter;
    }

    public Money getUnitCost() {
        return unitCost;
    }

    public String getReference() {
        return reference;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
