# 06 — Architecture

## 1. System Context (C4 Level 1)

```mermaid
flowchart TB
    guest(["Guest / Customer<br/>มือถือเป็นหลัก มาจาก IG/FB/LINE"])
    admin(["Admin<br/>เจ้าของร้าน"])
    shop["🛹 Skateboard Shop<br/>ร้านค้าออนไลน์ + Back-office"]
    bank["แอปธนาคาร / PromptPay<br/>(ลูกค้าโอนเอง)"]
    carrier["ขนส่ง: ไปรษณีย์ไทย, Flash, Kerry, J&T<br/>(แอดมินใช้เว็บ/แอปเอง)"]
    mail["SMTP / Resend<br/>(Later: แจ้งเตือนอีเมล)"]
    guest -- "ช้อป สั่ง แนบสลิป ติดตาม (HTTPS)" --> shop
    admin -- "จัดการสินค้า ตรวจสลิป บันทึก tracking" --> shop
    guest -. "โอนเงิน" .-> bank
    admin -. "เช็กยอดเข้า" .-> bank
    admin -. "สร้างรายการส่ง" .-> carrier
    guest -. "ติดตามพัสดุผ่าน tracking URL" .-> carrier
    shop -. "Later" .-> mail
```

## 2. Containers (C4 Level 2)

```mermaid
flowchart LR
    browser["Web Browser<br/>HTML + HTMX + Alpine.js + Tailwind CSS"]
    subgraph host["Docker host (VPS / Fly.io / Railway)"]
        app["Spring Boot App<br/>Java 21+ · Thymeleaf SSR<br/>Spring MVC · Security · Data JPA<br/>Flyway · Scheduler"]
        db[("PostgreSQL 16+<br/>data + full-text search")]
        vol[/"Volume: uploads/<br/>สลิป (private) · รูปสินค้า (public)"/]
    end
    cdn["Cloudflare (DNS, TLS, cache static/รูป)"]
    browser -- HTTPS --> cdn --> app
    app -- JDBC/HikariCP --> db
    app -- FileStorage --> vol
```

## 3. Modules (Package-by-Feature)

```mermaid
flowchart TB
    subgraph web["Web layer (ในแต่ละ module: web/)"]
        sf["storefront controllers"]
        ad["admin controllers"]
    end
    identity["identity<br/>User, Address, Auth"]
    catalog["catalog<br/>Category, Brand, Product, Variant, Image, Banner"]
    inventory["inventory<br/>reserve/commit/release, movements"]
    cart["cart<br/>Cart, CartItem, merge"]
    ordering["ordering<br/>Order, Checkout, Pricing, Expiry"]
    payment["payment<br/>Payment, Review"]
    shipping["shipping<br/>Shipment, Carrier"]
    storage["storage<br/>FileStorage"]
    common["common<br/>Money, errors, time, web config"]

    sf & ad --> catalog & cart & ordering & payment & shipping & identity
    cart --> catalog
    ordering --> cart & inventory & catalog & identity
    payment --> ordering & inventory & storage
    shipping --> ordering
    inventory --> catalog
    catalog --> storage
```

กฎ: ลูกศรชี้ทางเดียว (ห้ามวน) — `payment`/`shipping` เปลี่ยนสถานะออเดอร์ผ่าน public API ของ `ordering` (`OrderLifecycle`) เท่านั้น ตรวจด้วย Spring Modulith

## 4. โครงสร้างโค้ด

```
skateboard_shop/
├── CLAUDE.md
├── docs/                         ← เอกสารชุดนี้
├── docker-compose.yml            ← postgres (+ app ใน profile prod)
├── Dockerfile                    ← multi-stage (build → jre)
├── pom.xml                       ← Maven
├── tailwind.config.js / src/main/tailwind/app.css
└── src/
    ├── main/java/com/skateshop/
    │   ├── SkateShopApplication.java
    │   ├── common/        money/ · error/ · web/ (GlobalExceptionHandler, HtmxHelpers) · time/
    │   ├── identity/      domain/ · application/ · infra/ · web/{storefront,admin}/
    │   ├── catalog/       domain/ · application/ · infra/ · web/{storefront,admin}/
    │   ├── inventory/     domain/ · application/ · infra/ · web/admin/
    │   ├── cart/          domain/ · application/ · infra/ · web/storefront/
    │   ├── ordering/      domain/ · application/ · infra/ · web/{storefront,admin}/
    │   ├── payment/       domain/ · application/ · infra/ · web/{storefront,admin}/
    │   ├── shipping/      domain/ · application/ · infra/ · web/admin/
    │   ├── storage/       FileStorage · LocalFileStorage
    │   └── config/        SecurityConfig · WebConfig · SchedulingConfig · ShopProperties
    ├── main/resources/
    │   ├── application.yml · application-dev.yml · application-prod.yml
    │   ├── db/migration/  V1__identity.sql · V2__catalog.sql · ...
    │   ├── messages_th.properties
    │   ├── static/        css/app.css (built) · js/htmx.min.js · js/alpine.min.js · img/
    │   └── templates/
    │       ├── layouts/   storefront.html · admin.html · auth.html
    │       ├── fragments/ header.html · footer.html · product-card.html · bag-drawer.html · pagination.html · toast.html
    │       ├── storefront/ home · plp · pdp · search · bag · checkout · pay · account/* · pages/*
    │       └── admin/     dashboard · products/* · inventory/* · orders/* · catalog/* · banners/*
    └── test/java/com/skateshop/  (unit + integration + web + modulith)
```

### Layer ในแต่ละ module

| Layer | หน้าที่ | ห้าม |
|---|---|---|
| `web/` | รับ request, validate form (`@Valid`), เรียก application service, เลือก template/fragment | business logic, เรียก repository ตรง |
| `application/` | use case + `@Transactional`, ตรวจ ownership, ประสาน module | รู้จัก HTTP/Model/Thymeleaf |
| `domain/` | Entity, Value Object, Enum, กฎ transition | พึ่ง Spring (ยกเว้น JPA annotations) |
| `infra/` | Repository (Spring Data), query พิเศษ, adapter | – |

**View Model**: controller ส่ง DTO/record ไป template — **ไม่ส่ง JPA entity ตรงไป Thymeleaf** (กัน lazy-loading และ data leak); ตั้ง `spring.jpa.open-in-view=false`

## 5. Request Routing

| Path | Access | Layout |
|---|---|---|
| `/`, `/c/**`, `/brands/**`, `/p/**`, `/search`, `/sale`, `/new`, `/pages/**` | public | storefront |
| `/bag/**` | public (cookie cart) | storefront |
| `/login`, `/register` | anonymous | auth |
| `/checkout/**`, `/orders/**`, `/account/**` | `CUSTOMER` (หรือ ADMIN) | storefront |
| `/admin/**` | `ADMIN` | admin |
| `/media/public/**` | public (รูปสินค้า, cache 1y) | – |
| `/media/proofs/{key}` | owner หรือ ADMIN | – |
| `/actuator/health` | public; อื่น ๆ ปิด | – |

## 6. HTMX Conventions

- Controller ตรวจ header `HX-Request` → คืน fragment (`"storefront/plp :: results"`) แทนทั้งหน้า
- Out-of-band swap สำหรับ badge ตะกร้า: `<span id="bag-count" hx-swap-oob="true">`
- CSRF: `<body hx-headers='{"X-CSRF-TOKEN": "[[${_csrf.token}]]"}'>`
- Filter บน PLP ใช้ `hx-get` + `hx-push-url="true"` → URL แชร์ได้, back button ทำงาน
- Error 4xx จาก HTMX → `HX-Retarget` ไปที่ toast container

## 7. Deployment

```mermaid
flowchart LR
    dev["Developer push → GitHub"] --> ci["GitHub Actions<br/>mvn verify (Testcontainers)<br/>build image"]
    ci --> reg["GHCR image"]
    reg --> vps["VPS (Docker Compose)<br/>app + postgres + caddy(TLS)"]
    vps --> bk[("Backup: pg_dump รายวัน → R2/S3")]
```

ทางเลือก: **Railway / Render / Fly.io** (managed Postgres) ถ้าไม่อยากดูแล VPS — ต้องย้าย `uploads/` ไป R2 ก่อน (filesystem ไม่ถาวร)

## 8. Technology Choices

| ส่วน | เลือก | หมายเหตุ |
|---|---|---|
| Language | Java 21 LTS (หรือ 25 LTS ถ้า Spring Boot รุ่นที่ใช้รองรับ) | records, pattern matching, virtual threads |
| Framework | Spring Boot (stable ล่าสุดตอน init — ตรวจที่ start.spring.io) | Web, Security, Data JPA, Validation, Actuator, Thymeleaf |
| Build | Maven | |
| DB | PostgreSQL 16+ + Flyway | `citext`, `jsonb`, `tsvector` |
| View | Thymeleaf + Layout Dialect + `thymeleaf-extras-springsecurity6` | |
| JS | HTMX 2.x + Alpine.js 3.x (vendored ใน `static/js`) | ไม่มี npm runtime |
| CSS | Tailwind CSS standalone CLI (รันผ่าน Maven `exec` / `make css`) | |
| Image | Thumbnailator หรือ imgscalr (resize) + WebP | |
| Test | JUnit 5, AssertJ, Mockito, Testcontainers, Spring Modulith test, (Later) Playwright | |
| Quality | Spotless (google-java-format), JaCoCo | |
| Local | Docker Compose (postgres + mailpit ในอนาคต) | |
