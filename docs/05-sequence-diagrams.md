# 05 — Sequence & Activity Diagrams

## 1. Add to Bag (HTMX, Guest)

```mermaid
sequenceDiagram
    autonumber
    actor U as Guest
    participant B as Browser (HTMX+Alpine)
    participant C as BagController
    participant S as CartService
    participant DB as PostgreSQL
    U->>B: เลือก Width 8.25" แล้วกด Add to Bag
    B->>C: POST /bag/items (variantId, qty, X-CSRF-TOKEN, cookie CART_ID?)
    C->>S: addItem(cartRef, variantId, qty)
    S->>DB: SELECT variant (active, on_hand - reserved)
    alt available >= qty ในตะกร้ารวม
        S->>DB: UPSERT cart / cart_item
        S-->>C: CartView(count, lines)
        C-->>B: 200 fragment: bag-drawer + badge (hx-swap-oob) + Set-Cookie CART_ID
        B-->>U: เปิด drawer + toast "เพิ่มลงตะกร้าแล้ว"
    else ของไม่พอ
        S-->>C: InsufficientStock(available)
        C-->>B: 422 fragment: "เหลือเพียง N ชิ้น"
    end
```

## 2. Place Order (Checkout) ⭐

```mermaid
sequenceDiagram
    autonumber
    actor U as Customer
    participant C as CheckoutController
    participant O as CheckoutService<br/>@Transactional
    participant I as InventoryService
    participant P as PricingService
    participant DB as PostgreSQL
    U->>C: POST /checkout (addressId, checkoutToken)
    C->>O: placeOrder(userId, addressId, token)
    O->>DB: SELECT order WHERE checkout_token = ?
    alt token เคยใช้แล้ว (double submit)
        O-->>C: existing orderNumber
        C-->>U: 303 → /orders/{no}/pay
    else token ใหม่
        O->>DB: load cart items + variants (fresh prices)
        O->>P: quote(lines, address) → subtotal, shippingFee, total
        O->>I: reserve(lines sorted by variantId)
        loop ทุกรายการ
            I->>DB: UPDATE variants SET reserved=reserved+q<br/>WHERE id=? AND on_hand-reserved>=q
            alt affected = 0
                I-->>O: throw OutOfStockException(variant)
                Note over O,DB: ROLLBACK ทั้ง transaction
                O-->>C: error
                C-->>U: กลับ /checkout + "XYZ เหลือ N ชิ้น"
            end
        end
        O->>DB: INSERT order(PENDING_PAYMENT, due=now+24h), items(snapshot), payment(PENDING), history
        O->>DB: DELETE cart_items
        Note over O,DB: COMMIT
        O-->>C: orderNumber
        C-->>U: 303 → /orders/{no}/pay
    end
```

## 3. ลูกค้า 2 คนแย่งชิ้นสุดท้าย (Concurrency)

```mermaid
sequenceDiagram
    autonumber
    participant A as Tx A (Customer A)
    participant DB as PostgreSQL<br/>variant 42: on_hand=1, reserved=0
    participant B as Tx B (Customer B)
    A->>DB: UPDATE ... SET reserved=reserved+1 WHERE id=42 AND on_hand-reserved>=1
    Note over DB: A ได้ row lock, reserved=1
    B->>DB: UPDATE ... (เหมือนกัน)
    Note over B,DB: B รอ row lock ของ A
    A->>DB: COMMIT
    Note over DB: re-evaluate WHERE กับค่าใหม่:<br/>1-1 >= 1 → false
    DB-->>B: affected rows = 0
    B->>B: OutOfStockException → ROLLBACK
    Note over A,B: ผลลัพธ์: ขายได้ 1 ชิ้นพอดี ✅ (PostgreSQL READ COMMITTED<br/>re-check WHERE หลัง lock ถูกปล่อย)
```

## 4. Submit Slip → Admin Verify

```mermaid
sequenceDiagram
    autonumber
    actor U as Customer
    actor AD as Admin
    participant PC as PaymentController
    participant FS as FileStorage
    participant PR as PaymentReviewService<br/>@Transactional
    participant I as InventoryService
    participant DB as PostgreSQL
    U->>PC: POST /orders/{no}/payment-proof (file, amount, time)
    PC->>PC: ownership + status PENDING_PAYMENT + not expired
    PC->>FS: store(file) → validate type/magic/size → key
    PC->>DB: payment PROOF_SUBMITTED, order PAYMENT_REVIEW, history
    PC-->>U: "ได้รับสลิปแล้ว"
    AD->>PR: POST /admin/orders/{no}/payment/verify (version)
    PR->>DB: SELECT order FOR UPDATE / check version
    alt status == PAYMENT_REVIEW
        PR->>DB: payment VERIFIED (by, at)
        PR->>DB: order PAID + history
        PR->>I: commit(lines, orderNo)
        I->>DB: UPDATE on_hand-=q, reserved-=q + INSERT movement SALE
        PR-->>AD: ✅ ชำระเงินแล้ว
    else ถูกดำเนินการไปแล้ว / version ชน
        PR-->>AD: ⚠️ "ออเดอร์นี้ถูกดำเนินการแล้ว" (ไม่ตัดซ้ำ)
    end
```

## 5. Record Shipment

```mermaid
sequenceDiagram
    autonumber
    actor AD as Admin
    participant CR as Carrier website/app
    participant SC as AdminShipmentController
    participant SS as ShippingService
    participant DB as PostgreSQL
    actor U as Customer
    AD->>CR: สร้างรายการส่ง จ่ายค่าส่ง ได้เลขพัสดุ
    AD->>SC: POST /admin/orders/{no}/shipment (carrier, tracking, shippedOn)
    SC->>SS: ship(orderNo, cmd)
    SS->>SS: carrier.validate(tracking)
    alt รูปแบบถูก & order PROCESSING
        SS->>DB: INSERT shipment(SHIPPED, tracking_url)
        SS->>DB: order SHIPPED + history
        SS-->>SC: ok
        U->>DB: เปิด /account/orders/{no} เห็น tracking + ลิงก์
        U->>CR: กดติดตามพัสดุ
    else ไม่ถูกต้อง
        SS-->>SC: ValidationException → สถานะไม่เปลี่ยน
    end
```

## 6. Expire Unpaid Orders (Scheduler)

```mermaid
sequenceDiagram
    autonumber
    participant SCH as @Scheduled (every 5 min)
    participant EX as OrderExpiryService
    participant I as InventoryService
    participant DB as PostgreSQL
    SCH->>EX: expireOverdue()
    loop batch ละ 100 จนหมด
        EX->>DB: SELECT id FROM orders WHERE status='PENDING_PAYMENT'<br/>AND payment_due_at < now() FOR UPDATE SKIP LOCKED LIMIT 100
        loop ต่อออเดอร์ (transaction ย่อย)
            EX->>DB: order EXPIRED, payment CANCELLED, history(SYSTEM)
            EX->>I: release(lines)
            I->>DB: UPDATE reserved -= q
        end
    end
```

## 7. Login + Merge Bag

```mermaid
sequenceDiagram
    autonumber
    actor U as Guest
    participant SEC as Spring Security
    participant H as LoginSuccessHandler
    participant CS as CartService
    U->>SEC: POST /login (email, password, csrf)
    SEC->>SEC: authenticate (BCrypt)
    SEC->>H: onAuthenticationSuccess
    H->>CS: mergeGuestCart(cookie CART_ID, userId)
    CS->>CS: รวมจำนวน, cap ด้วย available และ 10
    H-->>U: clear CART_ID cookie, 302 → saved request (/checkout) หรือ /
```

## 8. Activity — Fulfillment แบบ Swimlane

```mermaid
flowchart TB
    subgraph Customer
        c1[เลือกสินค้า / ใส่ตะกร้า] --> c2[Checkout + ยืนยัน]
        c3[โอนเงิน + แนบสลิป]
        c4[ติดตามพัสดุ]
    end
    subgraph System
        s1{{Reserve stock}}
        s2{{ครบ 24 ชม.?}}
        s3{{EXPIRED + release}}
    end
    subgraph Admin
        a1{สลิปถูกต้อง?}
        a2[แพ็กสินค้า + ชั่ง/วัด]
        a3[สร้างรายการในเว็บขนส่ง]
        a4[บันทึก Tracking]
        a5[ยืนยันได้รับ → COMPLETED]
    end
    c2 --> s1 --> c3
    s1 --> s2
    s2 -- ยังไม่จ่าย --> s3
    c3 --> a1
    a1 -- ไม่ --> c3
    a1 -- ใช่ / commit stock --> a2 --> a3 --> a4 --> c4 --> a5
```
