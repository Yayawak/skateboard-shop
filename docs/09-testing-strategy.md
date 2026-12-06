# 09 — Testing Strategy

## 1. Test Pyramid

```mermaid
flowchart TB
    e2e["E2E (Later) — Playwright<br/>happy path: browse → bag → checkout → pay → admin verify → ship"]
    web["Web / Security — @WebMvcTest + MockMvc<br/>สิทธิ์, redirect, HTMX fragment, CSRF, validation"]
    integ["Integration — @SpringBootTest + Testcontainers PostgreSQL<br/>repository query, transaction, concurrency, scheduler, Flyway"]
    unit["Unit — JUnit 5 + AssertJ (+ Mockito)<br/>Money, OrderStatus transitions, Pricing, Carrier regex, Order aggregate"]
    e2e --> web --> integ --> unit
```

| ระดับ | สัดส่วนโดยประมาณ | เวลา |
|---|---|---|
| Unit | 50% | < 5 วินาที |
| Integration (Testcontainers, reuse container) | 35% | < 2 นาที |
| Web/Security | 15% | < 30 วินาที |

**ห้ามใช้ H2** — ใช้ PostgreSQL จริงผ่าน Testcontainers เท่านั้น (CHECK, partial index, `SKIP LOCKED`, `citext`, `jsonb` ต้องทำงานเหมือน prod)

## 2. Conventions
- ชื่อ test: `methodOrScenario_condition_expectedResult` หรือ `@DisplayName("T-03 สองคนซื้อชิ้นสุดท้ายพร้อมกัน ขายได้ 1")`
- Test data ผ่าน **builder/fixture** (`aVariant().withStock(1).build()`), ไม่พึ่ง seed dev
- เวลา: inject `Clock` → ใช้ `MutableClock` ใน test เรื่องหมดอายุ
- Modulith: `ApplicationModules.of(SkateShopApplication.class).verify()`

## 3. Critical Test Cases (ต้องมีก่อนปิด milestone)

| ID | Scenario | Expected | Level | Req |
|---|---|---|---|---|
| T-01 | สั่งสินค้าที่มีสต็อกพอ | Order `PENDING_PAYMENT`, reserved เพิ่ม, snapshot ถูก, ตะกร้าว่าง | Integ | FR-ORD-03,04 |
| T-02 | สั่งเกินสต็อก (1 ใน 3 รายการไม่พอ) | ปฏิเสธ, **ไม่มีรายการใดถูกจอง**, ไม่มี order | Integ | FR-ORD-03 |
| T-03 | 50 threads สั่งพร้อมกัน สต็อก 5 | สำเร็จ = 5 พอดี, available = 0, ไม่มีค่าติดลบ | Integ | NFR-01 |
| T-04 | Admin กด verify ซ้ำ / 2 แอดมินพร้อมกัน | ตัดสต็อกครั้งเดียว, ครั้งที่สองได้ error ที่อ่านรู้เรื่อง | Integ | FR-PAY-04 |
| T-05 | Customer ยกเลิกตอน `PENDING_PAYMENT` | reserved คืน, on_hand เท่าเดิม | Integ | FR-ORD-08 |
| T-06 | Admin ยกเลิกหลัง `PAID` | on_hand คืน + movement `RETURN_TO_STOCK` | Integ | BR-07 |
| T-07 | Reject สลิป → แนบใหม่ → verify | payment เก่า `REJECTED` คงอยู่, ใหม่ `VERIFIED`, due ต่อ 24h | Integ | FR-PAY-05 |
| T-08 | บันทึก tracking รูปแบบผิด | ValidationException, order ยัง `PROCESSING`, ไม่มี shipment | Unit+Integ | FR-SHP-02 |
| T-09 | Customer A เปิดออเดอร์ / สลิป ของ B | 404 | Web | FR-PAY-06, ADR-005 |
| T-10 | Submit checkout ซ้ำ token เดิม | ได้ order เดิม, ไม่จองซ้ำ | Integ | FR-ORD-06 |
| T-11 | ออเดอร์เลยเวลา 24h | Scheduler → `EXPIRED`, reserved คืน; `PAYMENT_REVIEW` ไม่ถูกแตะ | Integ | FR-ORD-09 |
| T-12 | ราคาสินค้าเปลี่ยนหลังสั่ง | order_items ยังเป็นราคาเดิม | Integ | BR-03 |
| T-13 | Transition ที่ไม่อนุญาตทุกคู่ (เช่น `PENDING_PAYMENT → SHIPPED`) | `IllegalStateTransitionException` | Unit (parameterized จากตาราง 04) | BR-06 |
| T-14 | Login merge ตะกร้าเกิน available | cap ที่ available, แจ้ง notice | Integ | FR-CRT-04 |
| T-15 | อัปโหลดไฟล์ `.exe` เปลี่ยนนามสกุลเป็น `.jpg` | ปฏิเสธ (magic bytes) | Unit | NFR-03 |
| T-16 | Customer เข้า `/admin/**` | 403 | Web | FR-IDN-05 |
| T-17 | POST ไม่มี CSRF | 403 | Web | NFR-02 |
| T-18 | Flow ครบ place → slip → verify → pack → ship → complete | สถานะ + history ครบ 6 แถว, สต็อกถูก | Integ | – |

### ตัวอย่างโครง T-03
```java
@Test
@DisplayName("T-03 50 คนแย่งซื้อ สต็อก 5 → ขายได้ 5 พอดี")
void concurrentCheckout_neverOversells() throws Exception {
    var variant = fixtures.variant().stock(5).save();
    var customers = fixtures.customersWithCart(50, variant, 1);
    var start = new CountDownLatch(1);
    try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
        var results = customers.stream().map(c -> pool.submit(() -> {
            start.await();
            try { checkout.placeOrder(c.id(), c.addressId(), UUID.randomUUID()); return true; }
            catch (OutOfStockException e) { return false; }
        })).toList();
        start.countDown();
        long ok = results.stream().filter(f -> getQuietly(f)).count();
        assertThat(ok).isEqualTo(5);
    }
    assertThat(variants.findById(variant.id())).get()
        .satisfies(v -> assertThat(v.available()).isZero());
}
```

## 4. CI
GitHub Actions: `./mvnw -B verify` (Docker มีใน ubuntu runner → Testcontainers ใช้ได้) + JaCoCo report (service/domain ≥ 80%) + Spotless check
