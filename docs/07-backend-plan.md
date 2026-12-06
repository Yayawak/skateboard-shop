# 07 — Backend Plan (Backend-first)

> หลักการ: **ทุก milestone ทำ domain → service → test ให้เขียวก่อน แล้วค่อยต่อ controller/หน้า**
> Admin UI ทำจริงตั้งแต่ M2 (เพราะต้องใช้ใส่ข้อมูล) · หน้าร้านก่อน M6 = HTML ดิบพอให้เดิน flow ได้
> **สถานะ 2026-10-29: M0–M6 เสร็จ, M7 บางส่วน** · ติ๊ก `[x]` เมื่อเสร็จ และอัปเดตสถานะใน `CLAUDE.md` → *Current Status*

## Definition of Done (ทุก task)
- [ ] มี test ตามระดับที่กำหนดใน [09-testing](09-testing-strategy.md) และ `mvn verify` เขียว
- [ ] Migration ใหม่ไม่แก้ไฟล์ migration เก่า
- [ ] ไม่มี business logic ใน controller / template
- [ ] ข้อความ UI อยู่ใน `messages_th.properties`
- [ ] อ้าง Requirement ID ใน commit message (`feat(ordering): FR-ORD-03 reserve stock`)

---

## M0 — Foundation (1–2 วัน)
- [x] Init Spring Boot (Web, Thymeleaf, Security, Data JPA, Validation, Actuator, Flyway, PostgreSQL, Lombok?, DevTools) — groupId `com.skateshop`
- [x] `docker-compose.yml`: postgres (+ volume), `application-dev.yml` ชี้ไปที่ compose
- [x] Testcontainers base class `IntegrationTest` (`@ServiceConnection`) + Modulith verify test
- [x] `common`: `Money` (VO + JPA `AttributeConverter`), `BusinessException` hierarchy, `GlobalExceptionHandler` (HTML + HTMX aware), `Clock` bean (เพื่อ test เวลาได้)
- [x] Layout `storefront.html` / `admin.html` เปล่า + Tailwind CLI pipeline + vendored HTMX/Alpine
- [x] GitHub Actions (`mvn verify`) · [ ] Spotless + JaCoCo (ยังไม่ทำ)
- **Exit**: `docker compose up -d && ./mvnw spring-boot:run` เปิด `/` ได้, CI เขียว

## M1 — Identity & Access (2–3 วัน) · FR-IDN-*
- [x] `V1__identity.sql`: `users` (citext email), `addresses`
- [x] `User`, `Address`, `Role`; `UserRegistrationService` (BCrypt, email unique)
- [x] `SecurityConfig`: form login `/login`, logout, route rules (06 §5), CSRF, session fixation, remember-me (optional)
- [x] Admin bootstrap จาก `shop.admin.email/password` (env) ตอน start ถ้ายังไม่มี
- [x] `AddressService` (CRUD + default เดียว) + ownership
- [x] หน้า: register, login, account/addresses (HTML เรียบ ๆ)
- **Tests**: register duplicate email, login redirect saved request, `/admin` → 403 สำหรับ customer, address ของคนอื่น → 404

## M2 — Catalog & Inventory (4–6 วัน) · FR-CAT-*, FR-INV-*, FR-ADM-02/03
- [x] `V2__catalog.sql`: categories, brands, products, product_variants (CHECKs), product_images, banners
- [x] `V3__inventory.sql`: inventory_movements
- [x] `R__seed_dev.sql` (dev profile เท่านั้น): หมวด 2 ชั้น, ~15 แบรนด์, ~40 สินค้า/~100 variants
- [x] `CatalogQueryService`: PLP (filter category tree, brand, option, price range, inStock; sort; page 24), PDP by slug, search (`tsvector` + `ILIKE` fallback), featured, new arrivals
- [x] `ProductAdminService`: CRUD product + variants + images (reorder), deactivate (BR-08)
- [x] `FileStorage` + `LocalFileStorage` · [ ] image resize (thumb/card/zoom WebP) — ยังเสิร์ฟไฟล์ต้นฉบับ
- [x] `InventoryService`: `receive`, `adjust`, `reserve`, `commit`, `release`, `restock` — conditional UPDATE + movement log
- [x] Admin UI: products list (search, filter), product form (variants inline table ด้วย HTMX add row), image upload, inventory receive/adjust modal, categories, brands, banners
- **Tests**: reserve/commit/release unit+integration, **concurrent reserve 50 threads บน stock 5 → สำเร็จ 5 พอดี**, CHECK constraint ป้องกันติดลบ, PLP filter combos, deactivated product ไม่โผล่

## M3 — Cart & Checkout (4–5 วัน) · FR-CRT-*, FR-ORD-01..06,10
- [x] `V4__cart.sql`, `V5__ordering.sql` (orders, order_items, order_status_history, payments)
- [x] `CartService`: guest cookie cart, add/update/remove, validate (price change, inactive, insufficient), `mergeGuestCart`, cleanup guest carts > 30 วัน (scheduler)
- [x] `PricingService`: subtotal, shipping fee (shipping class + free threshold จาก `ShopProperties`)
- [x] `Order` aggregate + `OrderStatus.canTransitionTo` + history
- [x] `OrderNumberGenerator` (`SK-YYMMDD-XXXXX`, retry ถ้าชน)
- [x] `CheckoutService.placeOrder` (ตาม sequence 05 §2) + checkout token
- [x] `OrderQueryService.getForCustomer(no, userId)` → 404 ถ้าไม่ใช่เจ้าของ
- [x] `CustomerOrderService.cancel` (FR-ORD-08)
- [x] `OrderExpiryService` + `@Scheduled` (`SKIP LOCKED`)
- [x] หน้า (ดิบ): bag, checkout, order detail, orders list
- **Tests**: ดู 09 §3 รายการ T-01..T-06, T-09, T-10

## M4 — Payment (3–4 วัน) · FR-PAY-*
- [x] `PaymentService.submitProof` (validate file, store private, transitions)
- [x] `PaymentReviewService.verify / reject` (optimistic lock, commit stock, new payment row on reject, due +24h)
- [x] `ShopProperties.bank` (ชื่อบัญชี, เลขบัญชี, ธนาคาร, PromptPay ID) + สร้าง QR PromptPay (EMVCo payload → ZXing)
- [x] Proof viewer endpoint ตรวจสิทธิ์
- [x] Admin UI: orders list (tabs ตามสถานะ + badge count), order detail (สลิป zoom, ยอดที่ควรได้ vs ที่แจ้ง, ปุ่ม verify/reject + เหตุผล), dashboard counters
- [x] หน้าลูกค้า (ดิบ): pay page + countdown + upload
- **Tests**: T-04 (verify ซ้ำ), T-07 (reject → resubmit), ไฟล์ปลอม magic bytes, customer ดูสลิปคนอื่น → 404

## M5 — Shipping & Fulfillment (2–3 วัน) · FR-SHP-*
- [x] `V6__shipping.sql`
- [x] `Carrier` enum (regex + URL template), `ShippingService.ship / correctTracking / markDelivered`
- [x] `OrderLifecycle.startProcessing / complete / adminCancel` (restock เมื่อ committed)
- [x] Admin UI: ปุ่ม "เริ่มแพ็ก", ฟอร์ม shipment, แก้ tracking, "ส่งถึงแล้ว", ยกเลิก + เหตุผล; ตารางรอแพ็ก/รอส่ง
- [x] หน้าลูกค้า: timeline + tracking link
- **Tests**: T-08 (tracking ผิดรูปแบบไม่เปลี่ยนสถานะ), admin cancel หลังจ่าย → restock + movement, E2E flow integration (place → slip → verify → pack → ship → complete)

## M6 — Storefront UI (6–8 วัน)
ดู [08-frontend-plan](08-frontend-plan.md) — เปลี่ยนหน้าดิบทั้งหมดเป็นดีไซน์จริง (Preduce IA × Nike UX)

## M7 — Hardening & Deploy (3–4 วัน)
- [x] Error pages 404/403/500 ที่ออกแบบแล้ว, validation messages ไทยครบ
- [ ] Rate limit login (Bucket4j) · security headers (CSP ที่อนุญาต HTMX/Alpine) · `Secure` cookies
- [ ] SEO: meta/OG ต่อหน้า, `sitemap.xml`, `robots.txt`, canonical
- [ ] Structured logging (JSON prod), Actuator health/info, log สถานะ & สต็อก
- [x] Dockerfile multi-stage + compose profile `app` · [ ] Caddy (TLS), backup script
- [ ] Load sanity: k6 ยิง PLP/PDP + checkout พร้อมกัน
- [x] README (root) พร้อม screenshot สำหรับ portfolio

---

## Later Backlog (เรียงตามคุณค่า)
1. อีเมลแจ้งเตือนสถานะ (Spring Events `OrderStatusChanged` → `@TransactionalEventListener(AFTER_COMMIT)` → mail) — ทำให้เห็น event-driven ภายใน monolith
2. Journal/News (`posts`) + หน้าแรก section "Latest News"
3. Reviews + ดาว · Wishlist
4. คูปองส่วนลด
5. รายงานยอดขาย/สินค้าขายดี/กำไร (มี cost_price แล้ว)
6. พิมพ์ใบแพ็ก + ใบปะหน้า (PDF, OpenPDF)
7. JSON REST API `/api/v1` + OpenAPI (springdoc) — สำหรับ LINE OA / mobile
8. API ไปรษณีย์ไทย tracking (poll สถานะ → auto DELIVERED)
9. Payment Gateway PromptPay อัตโนมัติ
10. EN locale

---

## Admin & Customer Route Map (Commands)

| Method | Path | Use case | หมายเหตุ |
|---|---|---|---|
| GET | `/` `/c/{slug}` `/brands` `/brands/{slug}` `/p/{slug}` `/search?q=` `/sale` `/new` | UC-01..03 | HTMX fragment เมื่อ filter |
| GET | `/p/{slug}/quick-view` | UC-03 | fragment modal |
| POST | `/bag/items` · PATCH `/bag/items/{id}` · DELETE `/bag/items/{id}` | UC-04 | |
| GET/POST | `/register` `/login` · POST `/logout` | UC-05,06 | |
| GET/POST | `/account/addresses/**` | UC-07 | |
| GET/POST | `/checkout` | UC-08 | checkoutToken |
| GET | `/orders/{no}/pay` · POST `/orders/{no}/payment-proof` | UC-09 | multipart |
| GET | `/account/orders` · `/account/orders/{no}` | UC-10 | |
| POST | `/account/orders/{no}/cancel` | UC-11 | |
| GET | `/admin` | UC-27 | dashboard |
| * | `/admin/products/**` `/admin/categories/**` `/admin/brands/**` `/admin/banners/**` | UC-20,28 | |
| POST | `/admin/inventory/{variantId}/receive` · `/adjust` | UC-21 | |
| GET | `/admin/orders?status=&q=` · `/admin/orders/{no}` | – | |
| POST | `/admin/orders/{no}/payment/verify` · `/payment/reject` | UC-22 | hidden `version` |
| POST | `/admin/orders/{no}/processing` | UC-23 | |
| POST | `/admin/orders/{no}/shipment` · PATCH `/admin/shipments/{id}` | UC-24 | |
| POST | `/admin/orders/{no}/complete` · `/cancel` | UC-25,26 | |

> HTML form ส่งได้แค่ GET/POST → ใช้ `HiddenHttpMethodFilter` (`_method=PATCH`) หรือ `hx-patch`
