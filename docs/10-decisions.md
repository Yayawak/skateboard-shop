# 10 — Architecture Decision Records (ADR)

> บันทึก "ทำไม" ของการตัดสินใจสำคัญ ถ้าจะเปลี่ยนการตัดสินใจใด ให้เพิ่ม ADR ใหม่ที่ `Supersedes` ตัวเดิม อย่าแก้ของเดิมทิ้ง

| ID | หัวข้อ | สถานะ |
|----|--------|--------|
| ADR-001 | Frontend: Thymeleaf + HTMX + Alpine.js + Tailwind (แทน React) | Accepted |
| ADR-002 | Product Variants — สต็อกอยู่ที่ระดับ SKU | Accepted |
| ADR-003 | จองสต็อก (Reserve) ตอนสร้างออเดอร์ + หมดอายุอัตโนมัติ | Accepted |
| ADR-004 | Server-side Cart (Guest = session, Customer = DB, merge ตอน login) | Accepted |
| ADR-005 | Session-based Auth (Spring Security Form Login + CSRF) | Accepted |
| ADR-006 | Modular Monolith แบบ Package-by-Feature (+ Spring Modulith) | Accepted |
| ADR-007 | เงิน = `BigDecimal` / `numeric(12,2)`, THB เท่านั้น, เวลาเก็บ UTC | Accepted |
| ADR-008 | ไฟล์สลิปเก็บผ่าน `FileStorage` interface | Accepted |
| ADR-009 | Idempotency ของ Checkout และการเปลี่ยนสถานะ | Accepted |
| ADR-010 | Storefront reference: โครงข้อมูลแบบ Preduce + UX แบบ Nike + ดีไซน์ของเราเอง | Accepted |
| ADR-011 | Catalog: Category แบบมีลำดับชั้น + Brand เป็น entity หลัก + Sale price | Accepted |
| ADR-012 | ปรับตอน implement: payment/shipping อยู่ใน `ordering`, ที่อยู่ snapshot เป็นคอลัมน์, Tailwind `@utility` | Accepted |

---

## ADR-001 — Frontend: Thymeleaf + HTMX + Alpine.js + Tailwind

**Context**
ตอนแรกแนะนำ React SPA แต่โจทย์จริงคือ (1) ร้านขายของจริงที่ต้องการหน้าสินค้าที่ SEO/แชร์ลิงก์ดี (2) portfolio สาย **Java Backend** (3) ทำคนเดียว ต้องการ deploy ง่าย (4) ต้องทำทั้งหน้าร้าน (guest/login) และ Admin

**Decision**
ใช้ **Server-Side Rendering ด้วย Thymeleaf** เป็นหลัก เสริมด้วย
- **HTMX** — interaction แบบไม่ reload หน้า (Add to Bag, filter สินค้า, อัปเดตจำนวนในตะกร้า, ตาราง Admin) โดย server ส่ง HTML fragment กลับมา
- **Alpine.js** — state เล็ก ๆ ฝั่ง client (เปิด/ปิด drawer, mega-menu, gallery, เลือก size)
- **Tailwind CSS** (standalone CLI ไม่ต้องมี Node) — ทำ UI สไตล์ Nike (minimal, ตัวหนังสือใหญ่, whitespace เยอะ)
- **Thymeleaf Layout Dialect** — layout แยก `storefront` / `admin`

**ทำไมไม่ React**
| ประเด็น | Thymeleaf+HTMX | React SPA |
|---|---|---|
| SEO / OG preview หน้าสินค้า | ได้ทันที (SSR) | ต้องทำเพิ่ม / ย้ายไป Next.js |
| Auth | Session + CSRF ของ Spring Security ใช้ได้เลย ปลอดภัยโดย default | JWT/refresh token/CORS ต้องออกแบบเอง |
| Deploy | 1 artifact (jar/container) | 2 ส่วน |
| ภาษาที่ต้องใช้ | Java เป็นหลัก | Java + TS ecosystem |
| ความเร็วทำ Admin (ตาราง/ฟอร์ม) | เร็วมาก | ปานกลาง |

**Consequences**
- (+) ทุก business rule อยู่ฝั่ง server ที่เดียว — validation ไม่ซ้ำสองที่
- (−) ไม่ได้โชว์ "REST API design" เต็มรูปแบบใน MVP → **ชดเชย**: service layer ออกแบบให้ UI-agnostic (controller บาง, logic อยู่ใน service) และวางแผน `/api/v1` (JSON) ไว้ใน Phase หลัง (สำหรับ LINE OA / mobile)
- (−) interaction ซับซ้อนมาก ๆ ทำยากกว่า React → ร้านค้าไม่ต้องการระดับนั้น ยอมรับได้
- ถ้าวันหนึ่งต้องการ SPA: service layer เดิมใช้ได้ เพิ่มแค่ REST controller

---

## ADR-002 — Product Variants (สต็อกระดับ SKU)

**Context** เอกสาร scope เดิมเก็บ `stock_quantity` ที่ `products` แต่สินค้าสเกตจริงมี "ตัวเลือก": Deck มีหน้ากว้าง (8.0", 8.25", 8.5"), Wheels มีขนาด/ความแข็ง (52mm 99A), Trucks มีขนาด (139, 149), เสื้อผ้ามีไซซ์ — เหมือน Nike ที่ต้องเลือก size ก่อน Add to Bag

**Decision** แยก `products` (ข้อมูลที่แชร์กัน: ชื่อ แบรนด์ รายละเอียด รูป) กับ `product_variants` (SKU, option เช่น `8.25"`, ราคา, สต็อก, น้ำหนัก/ขนาดกล่อง) สินค้าที่ไม่มีตัวเลือก (เช่น Bearings) = มี 1 variant ชื่อ `Default`

**Consequences** ตะกร้า/ออเดอร์อ้างอิง `variant_id` เสมอ; ราคาแสดงบน PLP = ช่วงราคาต่ำสุด–สูงสุดของ variant

---

## ADR-003 — Reserve สต็อกตอนสร้างออเดอร์ + หมดอายุ

**Context** ถ้าตัดสต็อกตอน "แอดมินยืนยันการโอน" (ตามเอกสารเดิม) ลูกค้า 2 คนจะสั่งชิ้นสุดท้ายได้ทั้งคู่ และ **โอนเงินทั้งคู่** → ร้านต้องคืนเงิน = ประสบการณ์แย่และงานแอดมินเพิ่ม

**Decision**
- `product_variants` มี `stock_on_hand` และ `stock_reserved`; `available = on_hand − reserved`
- **Place order** → reserve แบบ atomic:
  ```sql
  UPDATE product_variants
     SET stock_reserved = stock_reserved + :qty, version = version + 1
   WHERE id = :id AND stock_on_hand - stock_reserved >= :qty;
  -- affected rows = 0  → OutOfStockException (rollback ทั้งออเดอร์)
  ```
- **Payment verified** → commit: `on_hand -= qty, reserved -= qty` + บันทึก `inventory_movements(SALE)`
- **Cancel / Expire** (ก่อนจ่าย) → release: `reserved -= qty`
- **Cancel หลังจ่ายแล้ว (ก่อนส่ง)** → `on_hand += qty` + movement `RETURN_TO_STOCK` (การคืนเงินทำมือ บันทึกหมายเหตุ)
- ออเดอร์ `PENDING_PAYMENT` ที่ไม่แนบสลิปภายใน **24 ชม.** (config `shop.order.payment-window`) → Scheduler เปลี่ยนเป็น `EXPIRED` และ release
- Lock variants **เรียงตาม id** ก่อนอัปเดตหลายรายการ เพื่อกัน deadlock

**Consequences** ไม่มีวันขายเกิน; สต็อกที่ลูกค้าเห็น = `available`; มี test concurrency เป็นหลักฐาน

---

## ADR-004 — Server-side Cart

**Context** Thymeleaf เป็น SSR — ตะกร้าใน localStorage ใช้ไม่สะดวก และ Nike ให้ guest ใส่ตะกร้าได้โดยไม่ login

**Decision**
- ตาราง `carts` (`user_id` nullable, `session_token` nullable) + `cart_items`
- Guest: cart ผูกกับ cookie `CART_ID` (UUID, HttpOnly, 30 วัน)
- Login แล้ว: merge guest cart เข้า user cart (จำนวนรวมกัน cap ด้วย available) แล้วลบ guest cart
- ตะกร้า **ไม่จองสต็อก** — แค่แสดงเตือนถ้า available ไม่พอ; การจองเกิดตอน place order เท่านั้น
- Checkout ต้อง login (ไม่มี Guest Checkout ใน MVP)

---

## ADR-005 — Session-based Auth

Spring Security Form Login, `BCrypt` password, CSRF token ทุก form/HTMX request (ใส่ header `X-CSRF-TOKEN` ผ่าน `hx-headers`), Remember-me (optional), Roles: `CUSTOMER`, `ADMIN`
- `/admin/**` → `hasRole('ADMIN')`
- `/checkout/**`, `/account/**` → authenticated
- **Ownership check** ทำใน service (`orderService.getForCustomer(orderNumber, userId)`) — ถ้าไม่ใช่เจ้าของให้ตอบ **404** (ไม่บอกว่ามีออเดอร์นี้อยู่)
- Spring Session JDBC (optional, Phase 7) เพื่อให้ session รอด restart

---

## ADR-006 — Modular Monolith (Package-by-Feature)

แบ่ง module ตาม domain: `identity`, `catalog`, `inventory`, `cart`, `ordering`, `payment`, `shipping`, `storage`, `common` แต่ละ module มี `web/`, `domain/`, `application/` (service), `infra/` ภายใน module อื่นเรียกได้เฉพาะ public API (service/DTO) ของ module นั้น ไม่เข้าถึง repository ข้าม module ตรง ๆ — ตรวจด้วย **Spring Modulith** `ApplicationModules.verify()` ใน test

---

## ADR-007 — Money & Time

- เงิน: `BigDecimal` scale 2, DB `numeric(12,2)`, สกุล THB เท่านั้น, ปัดแบบ `HALF_UP`, แสดงผล `฿1,290.00`
- เวลา: เก็บ `timestamptz` (UTC) ใช้ `Instant` ใน Java, แสดงผลเป็น `Asia/Bangkok`
- `order_number` รูปแบบ `SK-YYMMDD-XXXXX` (สุ่ม base32 อ่านง่าย, unique constraint) — ไม่ใช้ id ตรง ๆ ใน URL

---

## ADR-008 — FileStorage interface

`FileStorage { StoredFile store(InputStream, contentType, originalName); Resource load(key); }`
- MVP: `LocalFileStorage` (โฟลเดอร์ `uploads/` นอก webroot) — เสิร์ฟผ่าน controller ที่ตรวจสิทธิ์เท่านั้น (สลิปเป็นข้อมูลส่วนตัว)
- รับเฉพาะ `image/jpeg`, `image/png`, `image/webp`, `application/pdf`, ≤ 5 MB, ตรวจ magic bytes, ตั้งชื่อไฟล์ใหม่เป็น UUID
- อนาคต: `S3FileStorage` (Cloudflare R2) สลับด้วย config
- รูปสินค้าใช้ interface เดียวกันแต่เสิร์ฟ public

---

## ADR-009 — Idempotency

- **Checkout double-submit**: ฟอร์ม checkout มี hidden `checkoutToken` (UUID ออกตอน render) → `orders.checkout_token UNIQUE` → submit ซ้ำ = redirect ไปออเดอร์เดิม
- **การเปลี่ยนสถานะ** ทำผ่าน domain method เท่านั้น (`order.markPaid()`), ตรวจ transition ที่อนุญาต + `@Version` optimistic locking → กดยืนยันซ้ำ/สองแท็บ = ครั้งที่สองล้มเหลวอย่างปลอดภัย ไม่ตัดสต็อกซ้ำ
- Release สต็อกตอน cancel ขึ้นกับ **สถานะก่อนหน้า** (reserved vs committed) ไม่ใช่ flag ลอย ๆ

---

## ADR-010 — Storefront Reference & Design Direction

**Context** ผู้ใช้ให้ reference 2 แหล่ง: **preduce.com** (ร้านสเกตไทยที่มีของจริง ~80 แบรนด์) และ **nike.com** (UX ช้อปปิ้งระดับโลก) และต้องการ "แบบนี้แต่เป็น variant ของเราเอง" ไม่ใช่ก๊อปปี้

**Decision — เอาอะไรจากใคร**
| เอาจาก Preduce (Information Architecture แบบร้านสเกตไทย) | เอาจาก Nike (Shopping UX) | ของเราเอง (Visual Identity) |
|---|---|---|
| Mega menu **แบรนด์** (popular + View All) และ **สินค้า** (หมวดย่อยครบ) | PLP: sidebar filter + sort + จำนวนผลลัพธ์ + ซ่อน/แสดง filter | ชื่อร้าน/โลโก้ของเราเอง (config `shop.name`) |
| Hero carousel (รองรับ YouTube/วิดีโอ) | PDP: gallery ใหญ่ + **size grid ต้องเลือกก่อน Add to Bag** | Palette: Concrete grey + Off-white + **สีเน้น 1 สี (Safety Orange `#FF5A1F`)** |
| สินค้าแนะนำ + Quick View | Bag drawer เลื่อนจากขวา + toast "Added to Bag" | Typography: Display condensed หนา (เช่น *Anton* / *Oswald*) + Body *IBM Plex Sans Thai* |
| Collab / Campaign strip | Header แบบ sticky, "Hi, Jay" เมื่อ login | Grid ภาพสินค้าพื้นหลังเทาอ่อน (แบบ Nike) แต่ card มีป้าย "NEW / SALE / ONLY 2 LEFT" สไตล์สติกเกอร์สเกต |
| News/Journal, Team, How to order, FAQ, IG feed, Newsletter | Account: Orders พร้อม timeline สถานะ | Section "Shop by Width" สำหรับ Deck (8.0–8.5") — จุดขายเฉพาะสเกต |
| TH/EN + ราคา THB | Mobile-first, bottom-sheet filter บนมือถือ | Micro-copy ภาษาไทยเป็นกันเอง |

**ไม่เอา (ตัด scope)**: สลับสกุลเงิน USD, ส่งต่างประเทศ, Reviews (Later), Wishlist (Later), Pop-up limited-time timer

**Consequences** ต้องมี `brands`, category ลำดับชั้น, `banners` (hero ที่แอดมินจัดการได้), `products.featured`; News/Journal ใช้ตาราง `posts` แบบ CMS-lite ใน Phase หลัง (หน้า Home เว้นที่ไว้ ซ่อนได้ถ้ายังไม่มีโพสต์)

---

## ADR-011 — Catalog Structure

- `categories.parent_id` (2 ชั้นพอ): **Skateboards** › Decks, Completes, Cruisers · **Parts** › Trucks, Wheels, Bearings, Hardware, Grip Tape, Bushings/Risers · **Shoes** · **Apparel** › T-Shirts, Hoodies, Pants, Hats, Socks · **Accessories** › Bags, Wax, Tools, Protective
- `brands` เป็น entity หลัก (หน้า `/brands/{slug}`, filter, mega menu) มี `featured` สำหรับ "Popular brands"
- Sale: `product_variants.compare_at_price` (ราคาเต็ม) — ถ้า > `price` ถือว่าลดราคา → หน้า `/sale`
- Option ของ variant เก็บแบบ `option_name` (เช่น "Width", "Size") + `option_value` ("8.25\"") — 1 มิติพอสำหรับ MVP (ไม่ทำ matrix สี×ไซซ์)

---

## ADR-012 — ปรับระหว่าง implement (2026-10-29)

**Supersedes บางส่วนของ ADR-006 และ docs/03**
1. **Payment + Shipment อยู่ใน module `ordering`** (sub-package `ordering.domain`) แทนการแยก module `payment` / `shipping` — เพราะเปลี่ยนสถานะร่วมกับ Order ใน transaction เดียวเสมอ และถ้าแยกจะเกิด dependency วน (หน้า order ต้องอ่าน payment/shipment, payment ต้องเปลี่ยน order) → module ที่ใช้งานจริง: `identity, catalog, inventory, cart, ordering, storage, common (OPEN), config, site`
2. **ที่อยู่ snapshot ในออเดอร์เป็นคอลัมน์ `ship_*`** (`@Embeddable AddressSnapshot`) แทน `jsonb` — query/ค้นหาด้วยเบอร์โทรง่ายกว่า และไม่ผูกกับ JSON mapper ของ Hibernate
3. **Module API = named interfaces** (`application`, `domain` ใน `package-info.java`); `infra` เป็น internal — ตรวจด้วย `ModularityTest`
4. **Tailwind v4**: class ที่ถูก `@apply` ต่อ (เช่น `btn`, `sticker`) ต้องประกาศด้วย `@utility`
5. **ข้อความหน้าเว็บ**: error/validation/status อยู่ใน `messages.properties`; ข้อความหน้าเพจยังอยู่ใน template (ย้ายเมื่อเพิ่ม EN)
