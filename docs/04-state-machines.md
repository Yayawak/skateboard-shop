# 04 — State Machines

> สถานะ 3 ชุดแยกกัน: **Order** (ภาพรวมธุรกิจ) · **Payment** (การชำระเงิน) · **Shipment** (พัสดุ)
> Client ไม่มีสิทธิ์ส่ง "สถานะ" เข้ามาตรง ๆ — ส่งได้แค่ **คำสั่ง (command)** เช่น `verify`, `ship` แล้ว domain ตัดสินว่าทำได้ไหม

## 1. Order

```mermaid
stateDiagram-v2
    [*] --> PENDING_PAYMENT : place order<br/>(reserve stock)
    PENDING_PAYMENT --> PAYMENT_REVIEW : customer submits slip
    PAYMENT_REVIEW --> PENDING_PAYMENT : admin rejects slip<br/>(due +24h)
    PAYMENT_REVIEW --> PAID : admin verifies<br/>(commit stock)
    PENDING_PAYMENT --> EXPIRED : system: due passed<br/>(release stock)
    PENDING_PAYMENT --> CANCELLED : customer/admin cancel<br/>(release stock)
    PAYMENT_REVIEW --> CANCELLED : customer/admin cancel<br/>(release stock)
    PAID --> PROCESSING : admin starts packing
    PAID --> CANCELLED : admin cancel<br/>(restock + manual refund)
    PROCESSING --> CANCELLED : admin cancel<br/>(restock + manual refund)
    PROCESSING --> SHIPPED : admin records tracking
    SHIPPED --> COMPLETED : admin marks delivered
    COMPLETED --> [*]
    CANCELLED --> [*]
    EXPIRED --> [*]
```

### Transition Table (source of truth สำหรับ `OrderStatus.canTransitionTo`)

| From \ To | PAYMENT_REVIEW | PENDING_PAYMENT | PAID | PROCESSING | SHIPPED | COMPLETED | CANCELLED | EXPIRED |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| **PENDING_PAYMENT** | ✅ C | | | | | | ✅ C/A | ✅ S |
| **PAYMENT_REVIEW** | | ✅ A | ✅ A | | | | ✅ C/A | |
| **PAID** | | | | ✅ A | | | ✅ A | |
| **PROCESSING** | | | | | ✅ A | | ✅ A | |
| **SHIPPED** | | | | | | ✅ A | | |
| **COMPLETED / CANCELLED / EXPIRED** | — terminal — |

`C` = Customer (เจ้าของ) · `A` = Admin · `S` = System

### Stock side-effect ตามสถานะ

| เหตุการณ์ | สถานะก่อนหน้า | ผลต่อสต็อก |
|---|---|---|
| place | – | `reserved += q` |
| verify | PAYMENT_REVIEW | `on_hand −= q`, `reserved −= q`, movement `SALE` |
| cancel / expire | PENDING_PAYMENT, PAYMENT_REVIEW | `reserved −= q` |
| cancel | PAID, PROCESSING | `on_hand += q`, movement `RETURN_TO_STOCK` |
| SHIPPED แล้ว | – | ยกเลิกไม่ได้ (คืนสินค้า = Later) |

`OrderStatus.isStockCommitted()` = `PAID | PROCESSING | SHIPPED | COMPLETED` — ใช้ตัดสินว่า cancel ต้อง release หรือ restock

## 2. Payment

```mermaid
stateDiagram-v2
    [*] --> PENDING : order placed
    PENDING --> PROOF_SUBMITTED : upload slip
    PROOF_SUBMITTED --> VERIFIED : admin verify
    PROOF_SUBMITTED --> REJECTED : admin reject
    REJECTED --> [*] : new Payment row<br/>created as PENDING
    PENDING --> CANCELLED : order cancelled/expired
    PROOF_SUBMITTED --> CANCELLED : order cancelled
    VERIFIED --> [*]
    CANCELLED --> [*]
```

> Reject แล้ว **สร้าง payment row ใหม่** (เก็บประวัติสลิปที่ถูกปฏิเสธไว้ ไม่เขียนทับ) — partial unique index รับประกันว่ามี active ได้แค่ 1

## 3. Shipment

```mermaid
stateDiagram-v2
    [*] --> SHIPPED : admin records carrier + tracking
    SHIPPED --> SHIPPED : correct tracking (logged)
    SHIPPED --> DELIVERED : admin marks delivered
    SHIPPED --> RETURNED : parcel returned to shop
    DELIVERED --> [*]
    RETURNED --> [*]
```

> MVP สร้าง shipment ตอนส่งจริงเท่านั้น (ไม่มีสถานะ `PENDING` ลอย ๆ) — `RETURNED` บันทึกไว้เพื่อแอดมินติดต่อลูกค้า (flow คืนเงิน = Later)

## 4. สถานะรวมที่ลูกค้าเห็น (Customer-facing label)

| Order status | ป้ายที่ลูกค้าเห็น | Timeline step |
|---|---|---|
| PENDING_PAYMENT | รอชำระเงิน (เหลือ HH:MM) | ① สั่งซื้อ |
| PAYMENT_REVIEW | กำลังตรวจสอบการชำระเงิน | ② ชำระเงิน |
| PAID / PROCESSING | กำลังเตรียมสินค้า | ③ เตรียมจัดส่ง |
| SHIPPED | จัดส่งแล้ว — {carrier} {tracking} | ④ จัดส่ง |
| COMPLETED | ได้รับสินค้าแล้ว | ⑤ สำเร็จ |
| CANCELLED / EXPIRED | ยกเลิกแล้ว / หมดเวลาชำระ | – |
