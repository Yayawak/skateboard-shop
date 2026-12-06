# 02 — Use Cases

## 1. Use Case Diagram

```mermaid
flowchart LR
    Guest(["👤 Guest"])
    Customer(["👤 Customer"])
    Admin(["🛠️ Admin"])
    System(["⏱️ System<br/>Scheduler"])

    Customer -. "is a (inherits)" .-> Guest

    subgraph Storefront["Storefront"]
        UC01(["UC-01 Browse catalog"])
        UC02(["UC-02 Search & filter"])
        UC03(["UC-03 View product"])
        UC04(["UC-04 Manage bag"])
        UC05(["UC-05 Register"])
        UC06(["UC-06 Login / Logout"])
        UC07(["UC-07 Manage addresses"])
        UC08(["UC-08 Checkout & place order"])
        UC09(["UC-09 Submit payment proof"])
        UC10(["UC-10 Track orders"])
        UC11(["UC-11 Cancel unpaid order"])
    end

    subgraph BackOffice["Admin Back-office"]
        UC20(["UC-20 Manage catalog"])
        UC21(["UC-21 Receive / adjust stock"])
        UC22(["UC-22 Review payment"])
        UC23(["UC-23 Start packing"])
        UC24(["UC-24 Record shipment"])
        UC25(["UC-25 Complete order"])
        UC26(["UC-26 Cancel order (admin)"])
        UC27(["UC-27 View dashboard"])
        UC28(["UC-28 Manage banners"])
    end

    UC30(["UC-30 Expire unpaid orders"])

    Guest --> UC01 & UC02 & UC03 & UC04 & UC05 & UC06
    Customer --> UC07 & UC08 & UC09 & UC10 & UC11
    Admin --> UC20 & UC21 & UC22 & UC23 & UC24 & UC25 & UC26 & UC27 & UC28
    System --> UC30

    UC08 -. "«include» reserve stock" .-> UC21
    UC08 -. "«extend» login required" .-> UC06
    UC22 -. "«include» commit stock" .-> UC21
```

> หมายเหตุ: Mermaid ไม่มี use-case diagram โดยตรง จึงใช้ flowchart แทน (วงรี = use case)

## 2. Use Case Catalog

| ID | Use case | Actor | Req. | Priority |
|---|---|---|---|---|
| UC-01 | Browse catalog (home, category, brand, sale) | Guest | FR-CAT-01,02,07,09 | M |
| UC-02 | Search & filter | Guest | FR-CAT-03,04 | M |
| UC-03 | View product (PDP / Quick view) | Guest | FR-CAT-05,06 | M |
| UC-04 | Manage bag | Guest | FR-CRT-* | M |
| UC-05 | Register | Guest | FR-IDN-01 | M |
| UC-06 | Login / Logout (+ merge bag) | Guest | FR-IDN-02, FR-CRT-04 | M |
| UC-07 | Manage addresses | Customer | FR-IDN-03 | M |
| UC-08 | Checkout & place order | Customer | FR-ORD-01..06 | M |
| UC-09 | Submit payment proof | Customer | FR-PAY-01,02,05 | M |
| UC-10 | Track orders | Customer | FR-ORD-07, FR-SHP-03 | M |
| UC-11 | Cancel unpaid order | Customer | FR-ORD-08 | M |
| UC-20 | Manage catalog (product, variant, image, category, brand) | Admin | FR-ADM-02,03 | M |
| UC-21 | Receive / adjust stock | Admin | FR-INV-* | M |
| UC-22 | Review payment (verify / reject) | Admin | FR-PAY-03,04 | M |
| UC-23 | Start packing | Admin | FR-SHP-01 | M |
| UC-24 | Record shipment & tracking | Admin | FR-SHP-02..04 | M |
| UC-25 | Complete order | Admin | FR-SHP-05 | M |
| UC-26 | Cancel order (admin) | Admin | BR-07 | M |
| UC-27 | View dashboard | Admin | FR-ADM-01, FR-INV-05 | M |
| UC-28 | Manage banners | Admin | FR-ADM-03 | M |
| UC-30 | Expire unpaid orders | System | FR-ORD-09 | M |

---

## 3. Use Case Specifications (ตัวหลัก)

### UC-04 Manage bag
| | |
|---|---|
| **Actor** | Guest / Customer |
| **Pre** | – |
| **Main flow** | 1. ผู้ใช้เลือก variant บน PDP (เช่น Width 8.25") 2. กด **Add to Bag** 3. ระบบตรวจว่า variant active และ available ≥ จำนวนรวมในตะกร้า 4. เพิ่ม/รวมจำนวน 5. แสดง toast + เปิด mini-bag drawer + อัปเดต badge |
| **Alt** | 1a. ยังไม่เลือก variant → ไฮไลต์ size grid "กรุณาเลือกขนาด" (ฝั่ง client + server) · 3a. ของไม่พอ → "เหลือเพียง N ชิ้น" · 3b. guest ยังไม่มี cart → สร้าง cart + set cookie |
| **Post** | cart_items อัปเดต (ไม่จองสต็อก) |

### UC-06 Login (+ merge bag)
| | |
|---|---|
| **Main flow** | 1. กรอกอีเมล/รหัส 2. Spring Security ยืนยันตัวตน 3. `AuthenticationSuccessHandler` เรียก `CartService.mergeGuestCart(cookieCartId, userId)` 4. redirect ไป `SavedRequest` (เช่น `/checkout`) หรือ `/` |
| **Alt** | 2a. ผิด → "อีเมลหรือรหัสผ่านไม่ถูกต้อง" (ไม่บอกว่าผิดตัวไหน) · 3a. รวมแล้วเกิน available → cap + แสดง notice ในตะกร้า |

### UC-08 Checkout & place order ⭐
| | |
|---|---|
| **Actor** | Customer |
| **Pre** | login แล้ว, ตะกร้าไม่ว่าง |
| **Main flow** | 1. เปิด `/checkout` → ระบบ validate ตะกร้า (active, available, ราคาปัจจุบัน) และออก `checkoutToken` 2. ลูกค้าเลือกที่อยู่ default หรือเพิ่มใหม่ 3. ระบบแสดงสรุป: รายการ, ค่าส่ง (ตาม shipping class), ยอดรวม 4. กด **ยืนยันคำสั่งซื้อ** 5. ใน **transaction เดียว**: (a) ตรวจ token ไม่ซ้ำ (b) โหลดราคาจาก DB ใหม่ (c) reserve สต็อกทุกรายการเรียงตาม variant_id (d) สร้าง order + items (snapshot) + payment(`PENDING`) (e) ล้างตะกร้า (f) บันทึก status history 6. redirect `/orders/{orderNumber}/pay` |
| **Alt** | 1a. ตะกร้ามีปัญหา → กลับไป `/bag` พร้อมข้อความต่อรายการ · 5c. รายการใดของไม่พอ → rollback ทั้งหมด, กลับ `/checkout` แจ้ง "Deck XYZ 8.25" เหลือ 1 ชิ้น" · 5a. token ซ้ำ (กดสองครั้ง) → redirect ไปออเดอร์เดิม · 5b. ราคาเปลี่ยนระหว่าง checkout → แจ้งให้ยืนยันใหม่ |
| **Post** | Order `PENDING_PAYMENT`, `payment_due_at = now + 24h`, stock_reserved เพิ่ม |
| **Rules** | BR-02, BR-03, BR-04, FR-ORD-06 |

### UC-09 Submit payment proof
| | |
|---|---|
| **Pre** | Order ของตนเอง สถานะ `PENDING_PAYMENT` และยังไม่เลย `payment_due_at` |
| **Main flow** | 1. หน้า pay แสดง QR PromptPay/บัญชี + ยอด + countdown 2. ลูกค้าอัปโหลดสลิป, เวลาโอน, ยอด 3. ระบบตรวจไฟล์ (type, magic bytes, ≤5MB) แล้วเก็บผ่าน `FileStorage` 4. Payment → `PROOF_SUBMITTED`, Order → `PAYMENT_REVIEW` 5. แสดง "ได้รับสลิปแล้ว กำลังตรวจสอบ" |
| **Alt** | 3a. ไฟล์ไม่ผ่าน → error ในฟอร์ม · Pre-fail: หมดเวลา → แสดง "ออเดอร์หมดอายุ" + ปุ่มสั่งใหม่ (ใส่ของกลับตะกร้า) · ยอดที่กรอก ≠ ยอดออเดอร์ → ยอมรับได้แต่ flag ให้ admin เห็นสีแดง |

### UC-22 Review payment ⭐
| | |
|---|---|
| **Actor** | Admin |
| **Pre** | Order `PAYMENT_REVIEW` |
| **Main flow (Verify)** | 1. Admin เปิดออเดอร์ เห็นสลิปขนาดใหญ่ + ยอดที่ควรได้ 2. ตรวจกับแอปธนาคาร 3. กด **ยืนยันการชำระเงิน** 4. ใน transaction: Payment `VERIFIED` (verified_by, verified_at) → Order `PAID` → commit สต็อก (on_hand −, reserved −) + movement `SALE` |
| **Alt (Reject)** | 3'. กด **ปฏิเสธ** + เหตุผล (ยอดไม่ตรง / สลิปไม่ชัด / ไม่พบยอดเข้า) → Payment `REJECTED`, Order กลับ `PENDING_PAYMENT`, `payment_due_at = now + 24h` |
| **Exception** | กดซ้ำ / แอดมินสองคนกดพร้อมกัน → transition ไม่ถูกต้องหรือ version ชน → แสดง "ออเดอร์นี้ถูกดำเนินการแล้ว" ไม่ตัดสต็อกซ้ำ |

### UC-24 Record shipment
| | |
|---|---|
| **Pre** | Order `PROCESSING` |
| **Main flow** | 1. Admin แพ็กของ ไปสร้างรายการส่งในเว็บ/แอปขนส่ง 2. กลับมากรอก carrier (THAILAND_POST / FLASH / KERRY / J&T / OTHER), tracking no., วันที่ส่ง 3. ระบบ validate รูปแบบเลข (เช่น ไปรษณีย์ไทย `^[A-Z]{2}\d{9}TH$`) 4. สร้าง Shipment `SHIPPED` + tracking_url → Order `SHIPPED` |
| **Alt** | 3a. รูปแบบไม่ตรง → error, สถานะไม่เปลี่ยน (Test case: "บันทึก Tracking ผิด") · แก้ไขภายหลัง → `PATCH` shipment, เก็บประวัติใน status history note |

### UC-30 Expire unpaid orders
| | |
|---|---|
| **Actor** | System (`@Scheduled(fixedDelay = 5m)`) |
| **Main flow** | 1. ค้นหา Order `PENDING_PAYMENT` ที่ `payment_due_at < now` (batch 100, `FOR UPDATE SKIP LOCKED`) 2. ต่อออเดอร์: Order → `EXPIRED`, Payment → `CANCELLED`, release reserved 3. บันทึก history `by = SYSTEM` |
| **Note** | `SKIP LOCKED` ทำให้รันหลาย instance ได้โดยไม่ประมวลผลซ้ำ; ออเดอร์ `PAYMENT_REVIEW` ไม่หมดอายุ (รอแอดมิน) |
