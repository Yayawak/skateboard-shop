# 🛹 SLAB Skate Supply — Skateboard Shop (Spring Boot)

ร้านอุปกรณ์สเก็ตบอร์ดออนไลน์ที่ **สต็อกของเอง** — Java 21 · Spring Boot 4 · Thymeleaf + HTMX + Alpine · Tailwind · PostgreSQL

> โปรเจกต์นี้เน้นความถูกต้องของระบบหลังบ้าน (transaction, concurrency, state machine, authorization, testing) มากกว่าจำนวนฟีเจอร์ — ดูเหตุผลทั้งหมดใน [`docs/`](docs/README.md)

![Home](docs/screenshots/home.jpg)

## ทำอะไรได้บ้าง

**ลูกค้า (Guest / Member)** — หน้าแรกแบบร้านสเกตไทย, mega menu หมวด/แบรนด์, PLP พร้อม filter (HTMX, URL แชร์ได้), PDP ต้องเลือกไซซ์ก่อนใส่ตะกร้า (แบบ Nike), Quick view, ตะกร้า guest + merge ตอน login, checkout หน้าเดียว, QR PromptPay พร้อมยอด, แนบสลิป, ติดตามพัสดุ, ประวัติคำสั่งซื้อ, สมุดที่อยู่

**แอดมิน** — แดชบอร์ด "ต้องทำวันนี้", ตรวจสลิป (ยืนยัน/ปฏิเสธพร้อมเหตุผล), แพ็ก → บันทึกเลขพัสดุ (ตรวจรูปแบบตามขนส่ง) → ปิดออเดอร์, ยกเลิก (คืนสต็อกอัตโนมัติ), จัดการสินค้า + variants + รูป, รับเข้า/ปรับสต็อกพร้อมประวัติ, หมวด/แบรนด์/แบนเนอร์, รายชื่อลูกค้า

| | | |
|---|---|---|
| ![PDP](docs/screenshots/pdp.jpg) | ![Pay](docs/screenshots/pay.jpg) | ![Admin](docs/screenshots/admin-verify-slip.jpg) |

## จุดที่ทำให้ไม่ใช่ CRUD ธรรมดา

| ปัญหา | วิธีแก้ | หลักฐาน |
|---|---|---|
| 2 คนซื้อชิ้นสุดท้ายพร้อมกัน | จองสต็อกตอนสั่งด้วย conditional `UPDATE … WHERE on_hand - reserved >= :qty` + DB `CHECK` | `ConcurrencyIntegrationTest` — 50 threads, สต็อก 5 → ขายได้ 5 พอดี |
| แอดมินกดยืนยันซ้ำ / 2 คนกดพร้อมกัน | `SELECT … FOR UPDATE` + state machine + version จากหน้าจอ | T-04 ตัดสต็อกครั้งเดียว |
| กด "ยืนยันคำสั่งซื้อ" สองครั้ง | `checkout_token` unique | T-10 |
| ลูกค้าไม่จ่าย | หมดอายุ 24 ชม. อัตโนมัติ (`FOR UPDATE SKIP LOCKED`) คืนสต็อก | T-11 |
| เปลี่ยนสถานะมั่ว | `Order` aggregate + ตาราง transition เดียว + audit history | T-13 (64 คู่) |
| ดูออเดอร์คนอื่น | ownership ใน service → 404 | T-09 |
| อัปโหลดไฟล์ปลอม | ตรวจ magic bytes, เก็บนอก webroot, เสิร์ฟผ่าน controller ที่ตรวจสิทธิ์ | T-15 |
| โมดูลพันกัน | Spring Modulith `verify()` | `ModularityTest` |

**117 tests** (unit + integration บน PostgreSQL จริงผ่าน Testcontainers + MockMvc security)

## เริ่มต้นใช้งาน (local)

ต้องมี Java 21 และ Docker

```bash
docker compose up -d                                    # PostgreSQL
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev   # http://localhost:8080
```

โปรไฟล์ `dev` สร้างข้อมูลตัวอย่างให้อัตโนมัติ (หมวด, 16 แบรนด์, ~30 สินค้า, ออเดอร์ทุกสถานะ):

| บัญชี | อีเมล | รหัสผ่าน |
|---|---|---|
| ลูกค้า | `jay@example.com` | `skate1234` |
| แอดมิน | `admin@skateshop.local` | `admin1234` → `/admin` |

```bash
./mvnw verify      # รัน test ทั้งหมด (ต้องเปิด Docker)
make css-watch     # แก้ template แล้ว build Tailwind ใหม่ (ดาวน์โหลด Tailwind CLI ให้เอง ไม่ต้องมี Node)
```

## Production

```bash
docker compose --profile app up -d --build
```
ตั้งค่าผ่าน environment: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `SHOP_NAME`, `SHOP_ADMIN_EMAIL`, `SHOP_ADMIN_PASSWORD`, `SHOP_BANK_NAME`, `SHOP_BANK_ACCOUNT_NAME`, `SHOP_BANK_ACCOUNT_NUMBER`, `SHOP_PROMPTPAY_ID`, `COOKIE_SECURE=true` (หลัง HTTPS) — ดู `src/main/resources/application.yml`

## โครงสร้าง

```
src/main/java/com/skateshop/
  identity/   ผู้ใช้ ที่อยู่ login            catalog/    สินค้า variants หมวด แบรนด์ แบนเนอร์
  inventory/  จอง/ตัด/คืนสต็อก + ประวัติ       cart/       ตะกร้า guest/member
  ordering/   checkout ออเดอร์ ชำระเงิน จัดส่ง   storage/    ไฟล์ (สลิป/รูป)
  common/     Money เวลา error HTMX helpers   site/       หน้าแรก หน้าเนื้อหา dev seed
src/main/resources/templates/  storefront/ account/ admin/ fragments/ layouts/
docs/                          requirements, use cases, ERD, state machines, sequences, ADRs
```

เอกสารทั้งหมด: [`docs/README.md`](docs/README.md) · กฎสำหรับ AI/ผู้พัฒนา: [`CLAUDE.md`](CLAUDE.md)
