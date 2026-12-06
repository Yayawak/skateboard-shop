# 03 — Domain Model & Database

## 1. ERD

```mermaid
erDiagram
    USERS ||--o{ ADDRESSES : has
    USERS ||--o| CARTS : owns
    USERS ||--o{ ORDERS : places
    CARTS ||--o{ CART_ITEMS : contains
    CART_ITEMS }o--|| PRODUCT_VARIANTS : refers
    CATEGORIES ||--o{ CATEGORIES : parent_of
    CATEGORIES ||--o{ PRODUCTS : groups
    BRANDS ||--o{ PRODUCTS : makes
    PRODUCTS ||--|{ PRODUCT_VARIANTS : has
    PRODUCTS ||--o{ PRODUCT_IMAGES : shows
    PRODUCT_VARIANTS ||--o{ INVENTORY_MOVEMENTS : logs
    PRODUCT_VARIANTS ||--o{ ORDER_ITEMS : sold_as
    ORDERS ||--|{ ORDER_ITEMS : contains
    ORDERS ||--o{ PAYMENTS : paid_by
    ORDERS ||--o| SHIPMENTS : ships_via
    ORDERS ||--o{ ORDER_STATUS_HISTORY : tracks

    USERS {
        bigint id PK
        citext email UK
        varchar password_hash
        varchar full_name
        varchar phone
        varchar role "CUSTOMER|ADMIN"
        boolean enabled
        timestamptz created_at
    }
    ADDRESSES {
        bigint id PK
        bigint user_id FK
        varchar recipient_name
        varchar phone
        varchar line1
        varchar subdistrict
        varchar district
        varchar province
        char postal_code
        boolean is_default
    }
    CATEGORIES {
        bigint id PK
        bigint parent_id FK
        varchar name
        varchar slug UK
        int sort_order
    }
    BRANDS {
        bigint id PK
        varchar name UK
        varchar slug UK
        varchar logo_key
        boolean featured
    }
    PRODUCTS {
        bigint id PK
        bigint category_id FK
        bigint brand_id FK
        varchar name
        varchar slug UK
        text description
        varchar option_name "Width|Size|null"
        varchar shipping_class "STANDARD|OVERSIZE"
        boolean featured
        boolean active
        tsvector search_vector
        timestamptz created_at
    }
    PRODUCT_VARIANTS {
        bigint id PK
        bigint product_id FK
        varchar sku UK
        varchar option_value "8.25in"
        numeric price
        numeric compare_at_price
        numeric cost_price
        int stock_on_hand
        int stock_reserved
        int low_stock_threshold
        int weight_g
        int length_mm
        int width_mm
        int height_mm
        boolean active
        int sort_order
        bigint version
    }
    PRODUCT_IMAGES {
        bigint id PK
        bigint product_id FK
        varchar storage_key
        varchar alt_text
        int sort_order
    }
    INVENTORY_MOVEMENTS {
        bigint id PK
        bigint variant_id FK
        varchar type "RECEIVE|ADJUST|SALE|RETURN_TO_STOCK"
        int quantity_delta
        int on_hand_after
        numeric unit_cost
        varchar reference "order no / note"
        bigint created_by FK
        timestamptz created_at
    }
    CARTS {
        bigint id PK
        bigint user_id FK "nullable, unique"
        uuid guest_token UK "nullable"
        timestamptz updated_at
    }
    CART_ITEMS {
        bigint id PK
        bigint cart_id FK
        bigint variant_id FK
        int quantity
    }
    ORDERS {
        bigint id PK
        varchar order_number UK
        bigint user_id FK
        varchar status
        numeric subtotal
        numeric shipping_fee
        numeric total_amount
        jsonb shipping_address
        uuid checkout_token UK
        timestamptz payment_due_at
        timestamptz placed_at
        bigint version
    }
    ORDER_ITEMS {
        bigint id PK
        bigint order_id FK
        bigint variant_id FK
        varchar product_name_snapshot
        varchar sku_snapshot
        varchar option_snapshot
        numeric unit_price
        int quantity
        numeric line_total
    }
    PAYMENTS {
        bigint id PK
        bigint order_id FK
        varchar method "BANK_TRANSFER"
        varchar status
        numeric amount_due
        numeric amount_declared
        timestamptz transferred_at
        varchar proof_key
        varchar reject_reason
        bigint verified_by FK
        timestamptz verified_at
        timestamptz created_at
    }
    SHIPMENTS {
        bigint id PK
        bigint order_id FK "unique"
        varchar carrier
        varchar tracking_number
        varchar tracking_url
        varchar status
        date shipped_on
        timestamptz delivered_at
        bigint version
    }
    ORDER_STATUS_HISTORY {
        bigint id PK
        bigint order_id FK
        varchar from_status
        varchar to_status
        varchar actor "user id or SYSTEM"
        varchar note
        timestamptz created_at
    }
```

**ตารางเสริม (ไม่อยู่ใน ERD หลัก):** `banners` (id, title, subtitle, image_key, video_url, link_url, sort_order, active, starts_at, ends_at) · `posts` (Later) · `spring_session` (Phase 7, optional)

## 2. Constraints & Indexes ที่สำคัญ

```sql
-- สต็อกห้ามเพี้ยน (ด่านสุดท้ายระดับ DB)
ALTER TABLE product_variants
  ADD CONSTRAINT chk_stock_non_negative CHECK (stock_on_hand >= 0 AND stock_reserved >= 0),
  ADD CONSTRAINT chk_reserved_le_on_hand CHECK (stock_reserved <= stock_on_hand),
  ADD CONSTRAINT chk_price_positive CHECK (price > 0);

ALTER TABLE cart_items  ADD CONSTRAINT uq_cart_variant UNIQUE (cart_id, variant_id),
                        ADD CONSTRAINT chk_qty CHECK (quantity BETWEEN 1 AND 10);
ALTER TABLE carts       ADD CONSTRAINT chk_owner CHECK (user_id IS NOT NULL OR guest_token IS NOT NULL);

-- 1 payment ที่ active ต่อออเดอร์
CREATE UNIQUE INDEX uq_active_payment ON payments(order_id)
  WHERE status IN ('PENDING','PROOF_SUBMITTED','VERIFIED');

-- query ที่ใช้บ่อย
CREATE INDEX ix_orders_user_placed   ON orders(user_id, placed_at DESC);
CREATE INDEX ix_orders_status        ON orders(status, placed_at DESC);
CREATE INDEX ix_orders_due           ON orders(payment_due_at) WHERE status = 'PENDING_PAYMENT';
CREATE INDEX ix_products_cat_active  ON products(category_id) WHERE active;
CREATE INDEX ix_products_brand       ON products(brand_id) WHERE active;
CREATE INDEX ix_products_search      ON products USING gin(search_vector);
CREATE INDEX ix_movements_variant    ON inventory_movements(variant_id, created_at DESC);
```

## 3. Domain Class Diagram (Aggregates)

```mermaid
classDiagram
    direction LR
    class Order {
        <<Aggregate Root>>
        -String orderNumber
        -OrderStatus status
        -Money subtotal
        -Money shippingFee
        -Money total
        -AddressSnapshot shippingAddress
        -Instant paymentDueAt
        -long version
        +place(items, address, fee)$ Order
        +submitPaymentProof()
        +markPaid(adminId)
        +rejectPayment(reason)
        +startProcessing()
        +markShipped()
        +complete()
        +cancel(actor, reason)
        +expire()
        -transitionTo(OrderStatus, actor, note)
    }
    class OrderItem {
        -Long variantId
        -String productNameSnapshot
        -String skuSnapshot
        -String optionSnapshot
        -Money unitPrice
        -int quantity
        +lineTotal() Money
    }
    class OrderStatus {
        <<enumeration>>
        PENDING_PAYMENT
        PAYMENT_REVIEW
        PAID
        PROCESSING
        SHIPPED
        COMPLETED
        CANCELLED
        EXPIRED
        +canTransitionTo(OrderStatus) boolean
        +isStockCommitted() boolean
    }
    class Payment {
        -PaymentStatus status
        -Money amountDue
        -String proofKey
        +submitProof(key, amount, at)
        +verify(adminId)
        +reject(reason)
    }
    class Shipment {
        -Carrier carrier
        -String trackingNumber
        -ShipmentStatus status
        +ship(carrier, tracking, date)$ Shipment
        +correctTracking(tracking)
        +markDelivered()
        +trackingUrl() String
    }
    class Carrier {
        <<enumeration>>
        THAILAND_POST
        FLASH
        KERRY
        JT
        OTHER
        +validate(trackingNo) boolean
        +urlFor(trackingNo) String
    }
    class ProductVariant {
        -String sku
        -Money price
        -Money compareAtPrice
        -int stockOnHand
        -int stockReserved
        +available() int
        +isOnSale() boolean
    }
    class InventoryService {
        <<Service>>
        +reserve(List~Line~) 
        +commit(List~Line~, orderNo)
        +release(List~Line~)
        +restock(List~Line~, orderNo)
        +receive(variantId, qty, cost, note)
        +adjust(variantId, delta, reason)
    }
    class Money {
        <<Value Object>>
        -BigDecimal amount
        +plus(Money) Money
        +times(int) Money
    }
    Order "1" *-- "1..*" OrderItem
    Order --> OrderStatus
    Order "1" o-- "0..*" Payment
    Order "1" o-- "0..1" Shipment
    Shipment --> Carrier
    OrderItem ..> ProductVariant : variantId
    InventoryService ..> ProductVariant : atomic UPDATE
```

## 4. Design Notes

1. **Order เป็น aggregate root** — เปลี่ยนสถานะผ่าน method ของ Order เท่านั้น, setter สถานะเป็น private, `transitionTo()` ตรวจ `canTransitionTo()` แล้วเพิ่ม `OrderStatusHistory`
2. **Payment / Shipment** เป็น entity แยกตาราง แต่ทำงานร่วมกับ Order ใน service transaction เดียว (`PaymentReviewService.verify()` เรียก `payment.verify()` + `order.markPaid()` + `inventory.commit()`)
3. **Stock ไม่ใช้ JPA dirty-checking** — ใช้ `@Modifying @Query` แบบ conditional UPDATE เพื่อความ atomic (ดู [ADR-003](10-decisions.md#adr-003--reserve-สต็อกตอนสร้างออเดอร์--หมดอายุ))
4. **Snapshot ที่อยู่** เก็บเป็นคอลัมน์ `ship_recipient_name … ship_postal_code` map เข้า `@Embeddable record AddressSnapshot` (ADR-012) — ใน ERD ด้านบนแสดงเป็น `shipping_address` เพื่อความกระชับ
5. **`version`** (optimistic lock) อยู่บน `orders`, `shipments`, `product_variants`
6. **Enum เก็บเป็น `varchar`** (`@Enumerated(STRING)`) + CHECK constraint ใน migration
7. **Soft-disable ไม่ใช่ soft-delete** — สินค้า/variant ที่มีออเดอร์แล้วใช้ `active=false`
