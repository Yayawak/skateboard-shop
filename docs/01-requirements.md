# 01 — Requirements (SRS-lite)

> **Priority**: `M` = Must (MVP) · `S` = Should (MVP ถ้าทัน) · `L` = Later
> ID ใช้อ้างอิงใน commit / test / use case เช่น `test: FR-ORD-03 concurrent last item`

## 1. Actors

| Actor | คำอธิบาย |
|---|---|
| **Guest** | ผู้เยี่ยมชมที่ยังไม่ login — ดูสินค้า ค้นหา ใส่ตะกร้าได้ |
| **Customer** | สมาชิกที่ login แล้ว — checkout, แนบสลิป, ดูออเดอร์/tracking |
| **Admin** | เจ้าของร้าน/พนักงาน — จัดการสินค้า สต็อก ตรวจสลิป จัดส่ง |
| **System** | งานอัตโนมัติ (Scheduler) — ยกเลิกออเดอร์ที่หมดเวลาชำระ |

---

## 2. Functional Requirements

### 2.1 Identity & Account (`IDN`)
| ID | Requirement | Pri |
|---|---|---|
| FR-IDN-01 | Guest สมัครสมาชิกด้วย ชื่อ, อีเมล (unique, case-insensitive), รหัสผ่าน (≥ 8 ตัว) | M |
| FR-IDN-02 | Login/Logout ด้วยอีเมล+รหัสผ่าน; login สำเร็จแล้วกลับไปหน้าเดิม (เช่น checkout) | M |
| FR-IDN-03 | Customer จัดการที่อยู่จัดส่งได้หลายที่ (เพิ่ม/แก้/ลบ/ตั้งค่า default) | M |
| FR-IDN-04 | Customer แก้ไขชื่อ เบอร์โทร และเปลี่ยนรหัสผ่าน | S |
| FR-IDN-05 | ระบบมี role `CUSTOMER`, `ADMIN`; admin คนแรกสร้างจาก config ตอน start | M |
| FR-IDN-06 | ลืมรหัสผ่าน (ลิงก์ reset ทางอีเมล) | L |

### 2.2 Catalog (`CAT`)
| ID | Requirement | Pri |
|---|---|---|
| FR-CAT-01 | แสดงหมวดสินค้าแบบ 2 ชั้น (เช่น Parts › Wheels) | M |
| FR-CAT-02 | แสดงหน้ารายการสินค้า (PLP) ตามหมวด / แบรนด์ / sale / new arrivals | M |
| FR-CAT-03 | Filter: หมวดย่อย, แบรนด์, option (เช่น width), ช่วงราคา, มีของเท่านั้น; Sort: ใหม่สุด, ราคา ↑↓, ขายดี (L) | M |
| FR-CAT-04 | ค้นหาสินค้าด้วยคำ (ชื่อ, แบรนด์, SKU) — PostgreSQL full-text/`ILIKE` | M |
| FR-CAT-05 | หน้ารายละเอียดสินค้า (PDP): รูปหลายรูป, ราคา (+ราคาเต็มถ้าลด), เลือก variant, สถานะสต็อก ("เหลือ 2 ชิ้น"), รายละเอียด, ข้อมูลจัดส่ง | M |
| FR-CAT-06 | Quick View (modal) จากการ์ดสินค้า | S |
| FR-CAT-07 | หน้าแบรนด์ทั้งหมด (A–Z) และหน้าแบรนด์เดี่ยว | M |
| FR-CAT-08 | สินค้าที่ `active = false` ไม่แสดงหน้าร้าน แต่ยังอยู่ในออเดอร์เก่า | M |
| FR-CAT-09 | หน้าแรก: hero banner (รูป/วิดีโอ), สินค้าแนะนำ, shop by category, popular brands, new arrivals, shop by width | M |
| FR-CAT-10 | Reviews / ดาว | L |

### 2.3 Cart (`CRT`)
| ID | Requirement | Pri |
|---|---|---|
| FR-CRT-01 | Guest และ Customer เพิ่มสินค้าลงตะกร้าได้ (ต้องเลือก variant) | M |
| FR-CRT-02 | แก้จำนวน / ลบรายการ; จำนวนสูงสุดต่อรายการ = min(available, 10) | M |
| FR-CRT-03 | ตะกร้าแสดงราคาปัจจุบันเสมอ และเตือนถ้าสินค้าหมด/ราคาเปลี่ยน/ปิดขาย | M |
| FR-CRT-04 | Login แล้ว merge ตะกร้า guest เข้าตะกร้าสมาชิก | M |
| FR-CRT-05 | Mini-bag drawer + จำนวนบน icon header อัปเดตทันที (HTMX) | M |

### 2.4 Checkout & Order (`ORD`)
| ID | Requirement | Pri |
|---|---|---|
| FR-ORD-01 | Checkout ต้อง login; เลือกที่อยู่ (หรือเพิ่มใหม่), สรุปรายการ, ค่าส่ง, ยอดรวม | M |
| FR-ORD-02 | Server คำนวณราคาและค่าส่งใหม่ทั้งหมดจาก DB (ไม่เชื่อค่าจาก client) | M |
| FR-ORD-03 | Place order จองสต็อกแบบ atomic — ถ้ารายการใดไม่พอ ทั้งออเดอร์ล้มเหลว พร้อมบอกว่ารายการไหน | M |
| FR-ORD-04 | บันทึก snapshot: ชื่อสินค้า, SKU, option, ราคาต่อหน่วย, ที่อยู่จัดส่ง | M |
| FR-ORD-05 | สร้าง `order_number` อ่านง่าย (`SK-261029-7KQ2M`) | M |
| FR-ORD-06 | กันการ submit ซ้ำ (checkout token) | M |
| FR-ORD-07 | Customer ดูรายการออเดอร์และรายละเอียด + timeline สถานะ | M |
| FR-ORD-08 | Customer ยกเลิกออเดอร์ได้เองเฉพาะสถานะ `PENDING_PAYMENT` / `PAYMENT_REVIEW` | M |
| FR-ORD-09 | ออเดอร์ที่ไม่แนบสลิปภายใน 24 ชม. → `EXPIRED` + คืนสต็อกที่จอง (System) | M |
| FR-ORD-10 | ทุกการเปลี่ยนสถานะบันทึกลง `order_status_history` (from, to, by, note, at) | M |

### 2.5 Payment (`PAY`)
| ID | Requirement | Pri |
|---|---|---|
| FR-PAY-01 | หน้า "รอชำระเงิน" แสดงบัญชีธนาคาร/QR PromptPay ของร้าน, ยอด, เวลาที่เหลือ | M |
| FR-PAY-02 | Customer อัปโหลดสลิป (jpg/png/webp/pdf ≤ 5MB) + เวลาโอน + ยอดที่โอน | M |
| FR-PAY-03 | Admin ดูสลิปแล้ว **Verify** หรือ **Reject** (ระบุเหตุผล) | M |
| FR-PAY-04 | Verify → Order `PAID` + ตัดสต็อกจริง (commit reservation) แค่ครั้งเดียว | M |
| FR-PAY-05 | Reject → ลูกค้าแนบสลิปใหม่ได้ (ภายในเวลาที่เหลือ + ต่ออายุ 24 ชม. หลัง reject) | M |
| FR-PAY-06 | สลิปดูได้เฉพาะเจ้าของออเดอร์และ admin | M |
| FR-PAY-07 | Payment Gateway (Omise/2C2P/Stripe PromptPay) | L |

### 2.6 Fulfillment & Shipping (`SHP`)
| ID | Requirement | Pri |
|---|---|---|
| FR-SHP-01 | Admin เปลี่ยน `PAID → PROCESSING` (เริ่มแพ็ก) | M |
| FR-SHP-02 | Admin สร้าง shipment: carrier (enum), tracking number (validate รูปแบบตาม carrier), วันที่ส่ง → Order `SHIPPED` | M |
| FR-SHP-03 | ระบบสร้าง tracking URL ตาม carrier อัตโนมัติ | M |
| FR-SHP-04 | Admin แก้ tracking ได้ถ้ากรอกผิด (บันทึกประวัติ) | M |
| FR-SHP-05 | Admin mark `DELIVERED` → Order `COMPLETED` | M |
| FR-SHP-06 | ค่าส่ง: อัตราคงที่ตาม `shipping_class` ของสินค้า (STANDARD ฿50, OVERSIZE ฿120 — ใช้คลาสที่แพงสุดในออเดอร์) + ส่งฟรีเมื่อยอด ≥ ฿2,500 (config) | M |
| FR-SHP-07 | ดึงสถานะจาก API ไปรษณีย์ไทย | L |

### 2.7 Inventory (`INV`)
| ID | Requirement | Pri |
|---|---|---|
| FR-INV-01 | Admin รับสินค้าเข้า (Receive) ระบุจำนวน + ต้นทุนต่อหน่วย + หมายเหตุ | M |
| FR-INV-02 | Admin ปรับสต็อก (Adjust ±) พร้อมเหตุผล (นับสต็อก, ชำรุด) | M |
| FR-INV-03 | ทุกการเปลี่ยน `stock_on_hand` บันทึก `inventory_movements` | M |
| FR-INV-04 | `stock_on_hand` ห้ามน้อยกว่า `stock_reserved` และห้ามติดลบ (DB CHECK) | M |
| FR-INV-05 | Dashboard แสดงสินค้าใกล้หมด (available ≤ `low_stock_threshold`) | M |

### 2.8 Admin Back-office (`ADM`)
| ID | Requirement | Pri |
|---|---|---|
| FR-ADM-01 | Dashboard: จำนวนออเดอร์รอตรวจสลิป / รอแพ็ก / รอส่ง, ยอดขายวันนี้/เดือนนี้, low stock | M |
| FR-ADM-02 | จัดการสินค้า + variants + รูป (อัปโหลดหลายรูป, จัดลำดับ) | M |
| FR-ADM-03 | จัดการหมวด, แบรนด์, banner หน้าแรก | M |
| FR-ADM-04 | รายการออเดอร์: tab ตามสถานะ, ค้นหาด้วยเลขออเดอร์/อีเมล/เบอร์, ช่วงวันที่ | M |
| FR-ADM-05 | หน้าออเดอร์: ข้อมูลลูกค้า, รายการ, สลิป, ปุ่ม action ตามสถานะที่ทำได้เท่านั้น, timeline | M |
| FR-ADM-06 | ดูรายชื่อลูกค้า + ประวัติการสั่ง | S |
| FR-ADM-07 | Export ออเดอร์ CSV | L |

### 2.9 Content (`CMS`)
| ID | Requirement | Pri |
|---|---|---|
| FR-CMS-01 | หน้าคงที่: How to order, FAQ, Shipping & Returns, Contact, About | M (เนื้อหา static template) |
| FR-CMS-02 | Journal/News (posts) + section บนหน้าแรก | L |
| FR-CMS-03 | Newsletter signup (เก็บอีเมล) | L |

---

## 3. Business Rules

| ID | Rule |
|---|---|
| BR-01 | `available = stock_on_hand − stock_reserved` ≥ 0 เสมอ |
| BR-02 | สต็อกถูกจองตอน place order, ตัดจริงตอน payment verified, คืนตอน cancel/expire |
| BR-03 | ราคาในออเดอร์ = ราคา ณ เวลา place order (snapshot) ไม่เปลี่ยนตามสินค้า |
| BR-04 | ยอดรวม = Σ(unit_price × qty) + shipping_fee; ไม่มีภาษีแยก (ราคารวม VAT แล้ว) |
| BR-05 | ออเดอร์ 1 ใบ มี payment ที่ active ได้ 1 รายการ; shipment 1 รายการ (MVP ไม่แยกส่งหลายกล่อง) |
| BR-06 | การเปลี่ยนสถานะต้องเป็นไปตาม [state machine](04-state-machines.md) เท่านั้น |
| BR-07 | Customer cancel ได้ก่อน `PAID`; หลัง `PAID` ต้องให้ admin cancel (คืนเงินนอกระบบ + note) |
| BR-08 | ห้ามแก้ไข/ลบ variant ที่มีออเดอร์อ้างอิง → ทำได้แค่ปิดขาย (`active=false`) |
| BR-09 | จำนวนต่อรายการในตะกร้า 1–10 |
| BR-10 | Reject สลิปแล้ว ต่อเวลาชำระให้อีก 24 ชม. นับจากเวลา reject |

---

## 4. Non-Functional Requirements

| ID | หมวด | Requirement |
|---|---|---|
| NFR-01 | Integrity | ไม่มีกรณีขายเกินสต็อก แม้มี request พร้อมกัน — มี test พิสูจน์ |
| NFR-02 | Security | BCrypt, CSRF ทุก POST, session cookie `HttpOnly`+`Secure`+`SameSite=Lax`, ownership check ทุก resource ของลูกค้า |
| NFR-03 | Security | Upload: ตรวจ content type + magic bytes + ขนาด, ไม่เสิร์ฟจาก static path |
| NFR-04 | Security | Rate limit login (5 ครั้ง/นาที/IP) — S |
| NFR-05 | Performance | PLP/PDP p95 < 300ms (server) ที่ 10k สินค้า; ใช้ index + pagination 24 รายการ/หน้า |
| NFR-06 | Performance | รูปสินค้า resize เป็น 3 ขนาด (thumb 400, card 800, zoom 1600) WebP |
| NFR-07 | Usability | Mobile-first (ลูกค้าส่วนใหญ่มาจาก IG/FB บนมือถือ), Lighthouse mobile ≥ 85 |
| NFR-08 | Usability | UI ภาษาไทยเป็นหลัก ข้อความทั้งหมดอยู่ใน `messages_th.properties` (พร้อมเพิ่ม EN) |
| NFR-09 | SEO | SSR, `<title>`/meta description/OG image ต่อสินค้า, `sitemap.xml`, slug URL |
| NFR-10 | Accessibility | Semantic HTML, alt รูป, focus state, contrast AA |
| NFR-11 | Observability | Structured log (JSON ใน prod), Actuator health, log ทุกการเปลี่ยนสถานะ/สต็อก |
| NFR-12 | Maintainability | Flyway migration เท่านั้น (ห้าม `ddl-auto=update`), test coverage service layer ≥ 80% |
| NFR-13 | Portability | `docker compose up` รันได้ทั้งระบบ |
| NFR-14 | Privacy | PDPA: เก็บเท่าที่จำเป็น, หน้า Privacy Policy, ลบบัญชีได้ (L) |
