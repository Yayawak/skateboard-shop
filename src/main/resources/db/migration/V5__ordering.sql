-- M3–M5 Ordering, payment, shipment (FR-ORD-*, FR-PAY-*, FR-SHP-*)
CREATE TABLE orders (
    id                  BIGSERIAL PRIMARY KEY,
    order_number        VARCHAR(20)    NOT NULL UNIQUE,
    user_id             BIGINT         NOT NULL REFERENCES users (id),
    status              VARCHAR(20)    NOT NULL,
    subtotal            NUMERIC(12, 2) NOT NULL,
    shipping_fee        NUMERIC(12, 2) NOT NULL,
    total_amount        NUMERIC(12, 2) NOT NULL,
    -- address snapshot (FR-ORD-04)
    ship_recipient_name VARCHAR(120)   NOT NULL,
    ship_phone          VARCHAR(20)    NOT NULL,
    ship_line1          VARCHAR(255)   NOT NULL,
    ship_subdistrict    VARCHAR(100)   NOT NULL,
    ship_district       VARCHAR(100)   NOT NULL,
    ship_province       VARCHAR(100)   NOT NULL,
    ship_postal_code    CHAR(5)        NOT NULL,
    checkout_token      UUID           NOT NULL UNIQUE,
    payment_due_at      TIMESTAMPTZ,
    placed_at           TIMESTAMPTZ    NOT NULL,
    version             BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT chk_order_status CHECK (status IN ('PENDING_PAYMENT', 'PAYMENT_REVIEW', 'PAID', 'PROCESSING',
                                                  'SHIPPED', 'COMPLETED', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT chk_order_total CHECK (total_amount = subtotal + shipping_fee)
);
CREATE INDEX ix_orders_user_placed ON orders (user_id, placed_at DESC);
CREATE INDEX ix_orders_status ON orders (status, placed_at DESC);
CREATE INDEX ix_orders_due ON orders (payment_due_at) WHERE status = 'PENDING_PAYMENT';

CREATE TABLE order_items (
    id                    BIGSERIAL PRIMARY KEY,
    order_id              BIGINT         NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    variant_id            BIGINT         NOT NULL REFERENCES product_variants (id),
    product_slug_snapshot VARCHAR(180)   NOT NULL,
    product_name_snapshot VARCHAR(160)   NOT NULL,
    brand_snapshot        VARCHAR(80)    NOT NULL,
    sku_snapshot          VARCHAR(60)    NOT NULL,
    option_snapshot       VARCHAR(80),
    unit_price            NUMERIC(12, 2) NOT NULL,
    quantity              INT            NOT NULL CHECK (quantity > 0),
    line_total            NUMERIC(12, 2) NOT NULL
);
CREATE INDEX ix_order_items_order ON order_items (order_id);

CREATE TABLE order_status_history (
    id          BIGSERIAL PRIMARY KEY,
    order_id    BIGINT      NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    actor       VARCHAR(40) NOT NULL,
    note        VARCHAR(500),
    created_at  TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_history_order ON order_status_history (order_id, created_at);

CREATE TABLE payments (
    id              BIGSERIAL PRIMARY KEY,
    order_id        BIGINT         NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    method          VARCHAR(20)    NOT NULL DEFAULT 'BANK_TRANSFER',
    status          VARCHAR(20)    NOT NULL,
    amount_due      NUMERIC(12, 2) NOT NULL,
    amount_declared NUMERIC(12, 2),
    transferred_at  TIMESTAMPTZ,
    proof_key       VARCHAR(255),
    reject_reason   VARCHAR(300),
    verified_by     BIGINT REFERENCES users (id),
    verified_at     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ    NOT NULL,
    CONSTRAINT chk_payment_status CHECK (status IN ('PENDING', 'PROOF_SUBMITTED', 'VERIFIED', 'REJECTED', 'CANCELLED'))
);
-- BR-05: only one live payment per order
CREATE UNIQUE INDEX uq_active_payment ON payments (order_id)
    WHERE status IN ('PENDING', 'PROOF_SUBMITTED', 'VERIFIED');

CREATE TABLE shipments (
    id              BIGSERIAL PRIMARY KEY,
    order_id        BIGINT      NOT NULL UNIQUE REFERENCES orders (id) ON DELETE CASCADE,
    carrier         VARCHAR(20) NOT NULL,
    tracking_number VARCHAR(60) NOT NULL,
    status          VARCHAR(20) NOT NULL,
    shipped_on      DATE        NOT NULL,
    delivered_at    TIMESTAMPTZ,
    version         BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT chk_carrier CHECK (carrier IN ('THAILAND_POST', 'FLASH', 'KERRY', 'JT', 'OTHER')),
    CONSTRAINT chk_shipment_status CHECK (status IN ('SHIPPED', 'DELIVERED', 'RETURNED'))
);
