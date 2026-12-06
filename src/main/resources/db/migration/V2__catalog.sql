-- M2 Catalog (FR-CAT-*, ADR-002, ADR-011)
CREATE TABLE categories (
    id         BIGSERIAL PRIMARY KEY,
    parent_id  BIGINT REFERENCES categories (id),
    name       VARCHAR(80)  NOT NULL,
    slug       VARCHAR(80)  NOT NULL UNIQUE,
    sort_order INT          NOT NULL DEFAULT 0
);
CREATE INDEX ix_categories_parent ON categories (parent_id);

CREATE TABLE brands (
    id       BIGSERIAL PRIMARY KEY,
    name     VARCHAR(80) NOT NULL UNIQUE,
    slug     VARCHAR(80) NOT NULL UNIQUE,
    logo_key VARCHAR(255),
    featured BOOLEAN     NOT NULL DEFAULT FALSE
);

CREATE TABLE products (
    id             BIGSERIAL PRIMARY KEY,
    category_id    BIGINT       NOT NULL REFERENCES categories (id),
    brand_id       BIGINT       NOT NULL REFERENCES brands (id),
    name           VARCHAR(160) NOT NULL,
    slug           VARCHAR(180) NOT NULL UNIQUE,
    description    TEXT,
    option_name    VARCHAR(40),
    shipping_class VARCHAR(20)  NOT NULL DEFAULT 'STANDARD',
    featured       BOOLEAN      NOT NULL DEFAULT FALSE,
    active         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version        BIGINT       NOT NULL DEFAULT 0,
    search_vector  TSVECTOR GENERATED ALWAYS AS (
        to_tsvector('simple', coalesce(name, '') || ' ' || coalesce(description, ''))) STORED,
    CONSTRAINT chk_shipping_class CHECK (shipping_class IN ('STANDARD', 'OVERSIZE'))
);
CREATE INDEX ix_products_cat_active ON products (category_id) WHERE active;
CREATE INDEX ix_products_brand ON products (brand_id) WHERE active;
CREATE INDEX ix_products_search ON products USING gin (search_vector);
CREATE INDEX ix_products_created ON products (created_at DESC) WHERE active;

CREATE TABLE product_variants (
    id                  BIGSERIAL PRIMARY KEY,
    product_id          BIGINT        NOT NULL REFERENCES products (id),
    sku                 VARCHAR(60)   NOT NULL UNIQUE,
    option_value        VARCHAR(40),
    price               NUMERIC(12, 2) NOT NULL,
    compare_at_price    NUMERIC(12, 2),
    cost_price          NUMERIC(12, 2),
    stock_on_hand       INT           NOT NULL DEFAULT 0,
    stock_reserved      INT           NOT NULL DEFAULT 0,
    low_stock_threshold INT           NOT NULL DEFAULT 2,
    weight_g            INT,
    length_mm           INT,
    width_mm            INT,
    height_mm           INT,
    active              BOOLEAN       NOT NULL DEFAULT TRUE,
    sort_order          INT           NOT NULL DEFAULT 0,
    version             BIGINT        NOT NULL DEFAULT 0,
    -- ADR-003: the database is the last line of defence against overselling
    CONSTRAINT chk_stock_non_negative CHECK (stock_on_hand >= 0 AND stock_reserved >= 0),
    CONSTRAINT chk_reserved_le_on_hand CHECK (stock_reserved <= stock_on_hand),
    CONSTRAINT chk_price_positive CHECK (price > 0),
    CONSTRAINT chk_compare_at CHECK (compare_at_price IS NULL OR compare_at_price > 0)
);
CREATE INDEX ix_variants_product ON product_variants (product_id);

CREATE TABLE product_images (
    id          BIGSERIAL PRIMARY KEY,
    product_id  BIGINT       NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    storage_key VARCHAR(255) NOT NULL,
    alt_text    VARCHAR(160),
    sort_order  INT          NOT NULL DEFAULT 0
);
CREATE INDEX ix_images_product ON product_images (product_id, sort_order);

CREATE TABLE banners (
    id         BIGSERIAL PRIMARY KEY,
    eyebrow    VARCHAR(60),
    title      VARCHAR(120) NOT NULL,
    subtitle   VARCHAR(200),
    image_key  VARCHAR(255),
    video_url  VARCHAR(255),
    link_url   VARCHAR(255),
    cta_label  VARCHAR(40),
    theme      VARCHAR(20)  NOT NULL DEFAULT 'DARK',
    sort_order INT          NOT NULL DEFAULT 0,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    starts_at  TIMESTAMPTZ,
    ends_at    TIMESTAMPTZ
);
