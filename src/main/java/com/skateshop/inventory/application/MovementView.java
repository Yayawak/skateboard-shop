package com.skateshop.inventory.application;

import com.skateshop.common.money.Money;
import com.skateshop.inventory.domain.InventoryMovement;
import java.time.Instant;

public record MovementView(Long id, String type, int delta, int onHandAfter, Money unitCost, String reference,
                           Long createdBy, Instant createdAt) {

    static MovementView of(InventoryMovement m) {
        return new MovementView(m.getId(), m.getType().name(), m.getQuantityDelta(), m.getOnHandAfter(),
                m.getUnitCost(), m.getReference(), m.getCreatedBy(), m.getCreatedAt());
    }
}
