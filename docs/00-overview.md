# 00 — ภาพรวมโปรเจกต์ (อ่านอันนี้ก่อน)

> เอกสารนี้สำหรับอ่านเพื่อเห็นภาพรวมใน 5 นาที รายละเอียดเชิงลึกอยู่ในไฟล์อื่นตาม [README](README.md)

## 1. เรากำลังสร้างอะไร

**ร้านขายอุปกรณ์สเกตบอร์ดออนไลน์ที่สต็อกของเอง** (ไม่ใช่ dropship) — ลูกค้าเลือกของ → ใส่ตะกร้า → สั่ง → โอนเงินแนบสลิป → แอดมินตรวจ → แพ็ก → ส่งผ่านขนส่ง → กรอก Tracking → ลูกค้าติดตามได้

**สองเป้าหมายพร้อมกัน**
1. 🛹 **ร้านใช้งานได้จริง** — ไม่ขายเกินสต็อก, แอดมินทำงานง่าย, หน้าร้านสวยแชร์ลิงก์ได้
2. 💼 **Portfolio สาย Java Backend** — โชว์ Transaction, Concurrency, State machine, Authorization, Testing (ไม่ใช่โชว์จำนวนฟีเจอร์)

## 2. ภาพรวมระบบ

```mermaid
flowchart LR
    G([Guest]) --> SF
    C([Customer]) --> SF
    A([Admin]) --> AD
    subgraph APP["Spring Boot Monolith (1 deployable)"]
        SF["Storefront<br/>Thymeleaf + HTMX"]
        AD["Admin Back-office<br/>Thymeleaf + HTMX"]
        SVC["Domain Services<br/>catalog · inventory · cart · ordering · payment · shipping"]
        SF --> SVC
        AD --> SVC
    end
    SVC --> DB[(PostgreSQL)]
    SVC --> FS[/"File Storage<br/>สลิป + รูปสินค้า"/]
    A -. "สร้างรายการส่งเอง" .-> CR["เว็บ/แอปขนส่ง<br/>ไปรษณีย์ไทย · Flash"]
    C -. "กดลิงก์ติดตาม" .-> CR
```

## 3. การตัดสินใจหลัก (สรุป — รายละเอียดใน [ADR](10-decisions.md))

| เรื่อง | ตัดสินใจ | เหตุผลสั้น ๆ |
|---|---|---|
| Frontend | **Thymeleaf + HTMX + Alpine + Tailwind** | SSR = SEO/แชร์ลิงก์ดี, deploy ตัวเดียว, auth ปลอดภัยด้วย session |
| หน้าตาร้าน | โครงแบบ **Preduce** + UX แบบ **Nike** + ดีไซน์ของเราเอง | ร้านสเกตไทยจริง × ประสบการณ์ช้อประดับโลก |
| สินค้า | **Product + Variants** (Deck 8.0/8.25/8.5") | สเกตต้องเลือก size เหมือนรองเท้า |
| สต็อก | **Reserve ตอนสั่ง** → commit ตอนจ่าย → หมดอายุ 24 ชม. | ไม่มีวันที่ 2 คนโอนเงินซื้อชิ้นสุดท้ายชิ้นเดียว |
| ตะกร้า | Server-side, guest ใส่ได้, merge ตอน login | เหมือน Nike |
| Checkout | ต้อง login | ติดตามออเดอร์ง่าย ลด scope |
| ชำระเงิน | โอน + แนบสลิป + แอดมินตรวจ | ไม่ต้องมี Payment Gateway |
| จัดส่ง | แอดมินกรอก Tracking เอง | ยังไม่ผูก API ขนส่ง |
| สถาปัตยกรรม | Modular Monolith (package-by-feature) | ร้านเดียวไม่ต้อง microservices |

## 4. Scope

| ✅ MVP | ⏭️ Later | ❌ ไม่ทำ |
|---|---|---|
| Catalog (หมวด, แบรนด์, variants, รูป, sale) | Journal/News, Team page | API ขนส่งทุกเจ้า |
| ค้นหา + filter + sort | อีเมลแจ้งเตือนสถานะ | เปรียบเทียบค่าส่งอัตโนมัติ |
| ตะกร้า (guest + member) | คูปอง/โปรโมชัน | COD, คืนเงินอัตโนมัติ |
| สมัคร/Login/ที่อยู่ | Reviews, Wishlist | Loyalty/แต้ม |
| Checkout + reserve stock | รายงานยอดขาย | Multi-vendor |
| โอนเงิน + สลิป + ตรวจสลิป | พิมพ์ใบแพ็ก/ใบปะหน้า | หลายคลัง/หลายสาขา |
| บันทึก Tracking + ลูกค้าดูสถานะ | ภาษาอังกฤษ (EN) | สกุลเงิน USD |
| Admin: dashboard, สินค้า, สต็อก, ออเดอร์, banner | JSON REST API `/api/v1` | |
| ประวัติสต็อก + ประวัติสถานะออเดอร์ | API ไปรษณีย์ไทย (tracking) | |

## 5. แผนพัฒนา (Backend-first)

```mermaid
flowchart LR
    M0["M0<br/>Foundation"] --> M1["M1<br/>Identity"] --> M2["M2<br/>Catalog +<br/>Inventory"] --> M3["M3<br/>Cart +<br/>Checkout"] --> M4["M4<br/>Payment"] --> M5["M5<br/>Shipping"] --> M6["M6<br/>Storefront UI<br/>(Preduce×Nike)"] --> M7["M7<br/>Hardening +<br/>Deploy"]
```

แต่ละ milestone: **ทำ domain + service + test ก่อน → แล้วค่อยทำหน้า** (ก่อน M6 หน้าร้านเป็น HTML ดิบพอให้ทดสอบ flow ได้; Admin ทำจริงตั้งแต่ M2) — รายละเอียดใน [07-backend-plan](07-backend-plan.md) และ [08-frontend-plan](08-frontend-plan.md)

## 6. อะไรทำให้โปรเจกต์นี้ "ไม่ใช่ CRUD ธรรมดา"

1. **กันขายเกินสต็อกภายใต้ concurrency** — atomic conditional update + test ยิงพร้อมกัน 50 thread
2. **State machine** ของ Order / Payment / Shipment แยกกัน เปลี่ยนสถานะผ่านกฎเท่านั้น
3. **Idempotency** — กดสั่งซ้ำ / กดยืนยันซ้ำ ไม่ทำให้ข้อมูลเพี้ยน
4. **Snapshot** ราคา ชื่อสินค้า ที่อยู่ ณ เวลาซื้อ
5. **Authorization ระดับ ownership** — ลูกค้าเห็นแค่ออเดอร์ตัวเอง (ตอบ 404)
6. **Audit trail** — ประวัติสต็อก + ประวัติสถานะ ใครทำอะไรเมื่อไหร่
7. **Testcontainers** — integration test กับ PostgreSQL จริง
