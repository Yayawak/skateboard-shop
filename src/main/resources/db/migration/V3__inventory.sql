-- M2 Inventory audit trail (FR-INV-03)
CREATE TABLE inventory_movements (
    id             BIGSERIAL PRIMARY KEY,
    variant_id     BIGINT      NOT NULL REFERENCES product_variants (id),
    type           VARCHAR(20) NOT NULL,
    quantity_delta INT         NOT NULL,
    on_hand_after  INT         NOT NULL,
    unit_cost      NUMERIC(12, 2),
    reference      VARCHAR(200),
    created_by     BIGINT REFERENCES users (id),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_movement_type CHECK (type IN ('RECEIVE', 'ADJUST', 'SALE', 'RETURN_TO_STOCK'))
);
CREATE INDEX ix_movements_variant ON inventory_movements (variant_id, created_at DESC);
