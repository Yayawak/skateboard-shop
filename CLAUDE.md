# CLAUDE.md — Skateboard Shop

Project memory for Claude. Read fully before any task. Keep it short and current; details live in `docs/`.

## What this is
Online skateboard shop that holds its own stock (not dropship). Spring Boot modular monolith, server-rendered.
Two goals: (1) usable by a real Thai shop, (2) Java backend portfolio — correctness (stock, transactions, state machines, authz, tests) over feature count.
Owner: Jay. Docs are Thai with English technical terms; **code, identifiers, commits, and this file are English**. UI is Thai: errors, validation and status labels come from `messages.properties` (message keys in exceptions); page copy is currently inline in templates (move to messages when EN is added).

## Stack (decided — see docs/10-decisions.md before changing anything here)
- Java 21+ · Spring Boot (Web MVC, Security, Data JPA, Validation, Actuator) · Maven
- PostgreSQL 16+ · Flyway (never `ddl-auto=update`) · `spring.jpa.open-in-view=false`
- Thymeleaf + Layout Dialect + HTMX 2 + Alpine.js 3 + Tailwind (standalone CLI) — **no React, no npm runtime**
- Tests: JUnit 5, AssertJ, Mockito, Testcontainers (PostgreSQL — **never H2**), Spring Modulith verify
- Local: `docker compose up -d` (postgres)

## Commands
```bash
docker compose up -d                 # postgres 16
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev   # seeds demo data: jay@example.com/skate1234, admin@skateshop.local/admin1234
./mvnw verify                        # 117 tests: unit + Testcontainers + MockMvc + Modulith (needs Docker)
make css                             # rebuild Tailwind after changing classes (make css-watch while editing); app.css is committed
docker compose --profile app up -d --build   # packaged app + db
```
Spring Boot 4.1 / Java 21. Main class `com.skateshop.SkateShopApplication`. Test base class `support.IntegrationTest`
(truncates all tables before each test, injects `MutableClock`, `Fixtures` builds data through real services).

## Architecture rules (non-negotiable)
1. **Package-by-feature**: `com.skateshop.{identity,catalog,inventory,cart,ordering,storage,common,config,site}`; each has `web/ application/ domain/ infra/`. Payment and shipment live **inside `ordering`** (same aggregate cluster/transactions). Other modules may use only `application` / `domain` named interfaces (`package-info.java`), never `infra`. `common` is an OPEN shared kernel. `site` = home, content pages, layout model, dev seeder. `ModularityTest` enforces this — keep it green.
2. **Controllers are thin**: validate → call one application service → pick template/fragment. No business logic in controllers or templates.
3. **Never pass JPA entities to templates** — map to `record` view models.
4. **Order status changes only via `Order` domain methods** (`markPaid()`, `cancel()`…) which check `OrderStatus.canTransitionTo` and append `order_status_history`. Clients send commands, never status values. Transition table: docs/04.
5. **Stock changes only via `InventoryService`** using conditional atomic UPDATE (`WHERE stock_on_hand - stock_reserved >= :qty`, check affected rows). Lock/update variants **sorted by id**. Every `stock_on_hand` change writes `inventory_movements`. Never read-modify-write stock in Java.
6. Stock lifecycle: **reserve** at place order → **commit** at payment verified → **release** on cancel/expire before paid → **restock** on admin cancel after paid. Decide by previous status (`isStockCommitted()`).
7. **Money**: `Money` value object over `BigDecimal` scale 2, `numeric(12,2)`, THB only, HALF_UP. Never `double`.
8. **Time**: store `timestamptz`/`Instant` (UTC), display `Asia/Bangkok`. Inject `Clock`; never call `Instant.now()` directly in domain/services.
9. **Ownership**: customer-scoped lookups go through `...ForCustomer(id, userId)` and return **404** when not owner.
10. **Idempotency**: checkout uses `checkout_token` (unique); state-changing admin forms carry `version` (optimistic lock).
11. **Snapshots**: order items store name/SKU/option/unit price; order stores address as `jsonb`.
12. **Uploads** go through `FileStorage`; validate content type + magic bytes + size ≤ 5MB; payment proofs are private (served by an authz-checked controller).
13. **Migrations**: new file per change (`V{n}__desc.sql`); never edit an applied migration. Enums stored as varchar + CHECK.
14. **HTMX**: detect `HX-Request` → return fragment; CSRF via `hx-headers`; filters use `hx-push-url`.

## Domain cheat-sheet
- Order: `PENDING_PAYMENT → PAYMENT_REVIEW → PAID → PROCESSING → SHIPPED → COMPLETED`; terminal `CANCELLED`, `EXPIRED`. Reject slip: `PAYMENT_REVIEW → PENDING_PAYMENT` (+24h).
- Payment: `PENDING → PROOF_SUBMITTED → VERIFIED | REJECTED`; reject creates a new payment row; `CANCELLED` when order dies.
- Shipment: created at `SHIPPED`; `→ DELIVERED | RETURNED`. Carrier enum validates tracking regex and builds URL.
- Unpaid orders expire after `shop.order.payment-window` (24h) via `@Scheduled` + `FOR UPDATE SKIP LOCKED`.
- Products have variants (Width/Size); stock is per variant: `available = on_hand − reserved`.
- Shipping fee: max `shipping_class` fee in order (STANDARD/OVERSIZE), free over threshold (config).
- Cart: server-side; guest via `CART_ID` cookie; merged on login; carts never reserve stock. Checkout requires login.

## Testing rules
- Every business rule gets a test; critical cases T-01..T-18 in docs/09 must exist before a milestone closes.
- Integration tests extend `IntegrationTest` (Testcontainers, `@ServiceConnection`). Use fixtures/builders, not dev seed.
- Reference requirement IDs: `@DisplayName("T-03 …")`, commits `feat(ordering): FR-ORD-03 …`.

## Frontend rules
- Design: "Concrete & Safety Orange" — tokens in docs/08 §1. IA inspired by preduce.com, shopping UX by nike.com, **never copy their assets, logos or copy**.
- Reuse fragments in `templates/fragments/` (docs/08 §6). Mobile-first.
- Thymeleaf gotcha: `th:replace`/`th:insert` run BEFORE `th:each`/`th:if` on the same tag — wrap in `<th:block th:each|th:if>`.
- SpEL map lookup with a variable key: `map.get(key)`, not `map[key]`. `th:on*` attributes can't take strings — use `data-*`.
- Layout content slots are wrapper `<div>/<main>` + inner `layout:fragment`, so child classes don't wipe layout padding.
- Products without photos render `fragments/art` SVG placeholders (kind from category, hue from id).

## Docs map
`docs/README.md` index · 00 overview · 01 requirements (FR/NFR/BR IDs) · 02 use cases · 03 ERD/domain · 04 state machines · 05 sequences · 06 architecture · 07 backend plan (milestone checklists) · 08 frontend plan (wireframes) · 09 testing · 10 ADRs.
When a decision changes: add an ADR in docs/10, then update this file. When a task completes: tick it in docs/07 and update *Current Status*.

## Current Status
- Milestone: **M0–M6 done (MVP feature-complete), M7 partly** — 2026-10-29
- Done: all storefront pages (guest + member), checkout, PromptPay QR + slip upload, admin back office (dashboard, orders, products/variants/images, inventory, categories, brands, banners, customers), dev seed, 117 tests green, Dockerfile, CI workflow, README with screenshots.
- Not done yet (M7 / Later): login rate limiting, CSP headers, sitemap.xml/robots/canonical, JSON logging, image resizing (originals served as uploaded), Spring Session JDBC, email notifications, EN locale, Playwright E2E in CI.
- Placeholders to replace before go-live: shop name "SLAB SKATE SUPPLY", bank account/PromptPay (env `SHOP_*`), carrier tracking regex/URLs (verify against carriers), static page copy (shipping/returns/privacy).
- Open questions: real shop name/logo · bank account & PromptPay ID · hosting (VPS vs Railway)
