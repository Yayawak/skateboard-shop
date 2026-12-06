# 11 — Learning Path: Spring Boot stack สำหรับโปรเจกต์นี้

> สำหรับคนที่คล่อง Java, SQL/PostgreSQL, Docker, Maven, GitHub และมีพื้นฐาน backend แล้ว แต่ยังไม่เคยใช้ Spring
> สิ่งที่ต้องเรียนจริงๆ มี 2 อย่าง: **วิธีคิดของ Spring** (IoC/DI, auto-configuration, proxy) และ **เครื่องมือแต่ละตัวต่อกันอย่างไร**
> ทุกหัวข้อชี้ไปที่ไฟล์จริงใน repo นี้ อ่านจบหัวข้อไหนก็เปิดโค้ดดูต่อได้ทันที
>
> **เวลาโดยประมาณ:** วันละ 2–3 ชม. ≈ 2 สัปดาห์ · Phase 0 → 1 → 2 → ไล่ 3 เส้นทาง → 3 → 4 → แบบฝึกหัดข้อ 1

## ภาพรวม: request หนึ่งครั้งวิ่งผ่านอะไรบ้าง

```
Browser ─▶ Spring Security filter chain ─▶ DispatcherServlet ─▶ @Controller
   ▲         (login, CSRF, ตรวจ role)       (Spring MVC)          │ ตรวจ input (@Valid)
   │                                                               ▼
 HTML ◀── Thymeleaf template ◀── Model (record/DTO) ◀── @Service (@Transactional)
                                                               │
                                       JPA/Hibernate หรือ JdbcClient ─▶ PostgreSQL (โครงตาราง: Flyway)
```

ทุกหัวข้อด้านล่างคือกล่องหนึ่งในภาพนี้

---

## Phase 0: วิธีคิดของ Spring (1–2 วัน) ⭐ สำคัญที่สุด

ถ้าข้ามส่วนนี้ ที่เหลือจะดูเป็นเวทมนตร์ทั้งหมด

| เรื่อง | ต้องเข้าใจอะไร | อ่านไฟล์ไหน |
|---|---|---|
| **IoC container / Bean** | Spring สร้าง object ให้แล้วฉีดเข้า constructor (DI) คลาสที่ติด `@Component`, `@Service`, `@Controller` หรือ `@Repository` จะกลายเป็น bean ที่มีตัวเดียว (singleton) | `ordering/application/CheckoutService.java` ดูว่า constructor รับ 10 dependency โดยไม่มีที่ไหน `new` เองเลย |
| **`@Configuration` + `@Bean`** | ใช้สร้าง bean ด้วยมือ กรณีที่คลาสไม่ใช่ของเราเอง | `common/time/TimeConfig.java` (bean ชื่อ `Clock`), `config/WebConfig.java` |
| **Auto-configuration** | ใส่ starter ใน pom แล้ว Boot ตั้งค่าให้เองตามของที่อยู่บน classpath เช่น เจอ driver postgres ก็สร้าง DataSource ให้ | `pom.xml`: ดูรายการ `spring-boot-starter-*` |
| **Configuration properties** | `application.yml` แยกตาม profile (`application-dev.yml`) ค่าใน yml bind เข้า record ได้แบบ type-safe และ env var อย่าง `SHOP_ADMIN_EMAIL` map เข้า `shop.admin.email` ให้อัตโนมัติ (relaxed binding) | `common/config/ShopProperties.java`, `application.yml`, `application-dev.yml` |
| **Profiles** | `@Profile("dev")` สั่งให้ bean บางตัวมีเฉพาะใน dev | `site/DevDataSeeder.java` |
| **Proxy** ⚠️ | `@Transactional`, `@Scheduled` และ security ทำงานผ่าน proxy ที่ครอบ bean ไว้ ผลคือ **ถ้าเรียก method ในคลาสเดียวกันเอง (self-invocation) annotation จะไม่ทำงาน** และ annotation บน private method ก็ไม่ทำงานเช่นกัน | ดูต่อใน Phase 1 |

**ลองทำ:** รันด้วย `--debug` แล้วอ่าน "CONDITIONS EVALUATION REPORT" ใน log จะเห็นว่า Boot เปิดหรือข้าม auto-config ตัวไหนเพราะอะไร

---

## Phase 1: ชั้นข้อมูล (2–3 วัน)

### 1. Flyway: ทางเดียวที่ใช้เปลี่ยน schema
- ตอนแอปสตาร์ท Flyway รันไฟล์ `V1__xxx.sql`, `V2__...` ตามลำดับ แล้วบันทึกไว้ในตาราง `flyway_schema_history` พร้อม checksum
- **ห้ามแก้ไฟล์ migration ที่รันไปแล้ว** ถ้าแก้ checksum จะไม่ตรงและแอปจะไม่ยอมสตาร์ท ถ้าต้องเปลี่ยนอะไรให้สร้างไฟล์ใหม่ `V6__...`
- โปรเจกต์ตั้ง `ddl-auto: none` ไว้ Hibernate จึงไม่สร้างหรือแก้ตารางเอง
- อ่าน `src/main/resources/db/migration/V1..V5` แล้วเปิด `psql` สั่ง `\d orders` ดูของจริงประกอบ

### 2. JPA / Hibernate: เรื่องที่คนมาจากภาษาอื่นมักพลาด
| แนวคิด | ดูที่ไหน |
|---|---|
| `@Entity`, `@Id`, `@Column`, `@OneToMany(cascade, orphanRemoval)` | `ordering/domain/Order.java`, `cart/domain/Cart.java` |
| **Persistence context + dirty checking**: โหลด entity มาแล้วแก้ field ได้เลย ตอน commit Hibernate สั่ง UPDATE ให้เองโดยไม่ต้องเรียก save | `PaymentService.verify()` แก้ `order.markPaid()` แล้วจบ ไม่มีการเรียก save |
| **`@Transactional`**: ขอบเขต transaction, `readOnly`, `propagation = MANDATORY` | `inventory/application/InventoryService.java` บังคับให้คนเรียกต้องมี transaction อยู่แล้ว |
| **Lazy loading** และ `open-in-view: false`: ถ้า template เข้าถึง entity ที่ lazy หลังปิด transaction ไปแล้ว จะเกิด `LazyInitializationException` จึงแปลงเป็น record ก่อนส่งให้ template ทุกครั้ง | `application.yml`, `OrderQueryService.toDetail()` |
| **`@Version`** (optimistic lock) และ **`@Lock(PESSIMISTIC_WRITE)`** (`SELECT … FOR UPDATE`) | `Order.java`, `ordering/infra/OrderRepository.java` (`lockByOrderNumber`) |
| `@Embeddable`, `AttributeConverter`, `@Enumerated(STRING)` | `AddressSnapshot.java`, `common/money/MoneyConverter.java` |

### 3. Spring Data JPA: repository ที่เขียนแค่ interface
- **Derived query:** ตั้งชื่อ method ให้ถูกรูปแบบแล้ว Spring สร้าง SQL ให้เอง เช่น `findByOrderNumberAndUserId` (ดู `OrderRepository`, `AddressRepository`)
- **`@Query`** ใช้เขียน JPQL หรือ native SQL เอง ส่วน **`@Modifying`** ใช้กับ UPDATE/DELETE (ดู `CartRepository`)

### 4. JdbcClient: เมื่อ SQL ตรงๆ เหมาะกว่า JPA
- **สต็อก:** ใช้ conditional UPDATE เพราะ dirty checking ของ JPA ป้องกัน race condition ไม่ได้ ดู `inventory/infra/StockRepository.java`
- **หน้า listing:** ใช้ aggregate query ครั้งเดียวได้ข้อมูลครบ ดู `catalog/infra/ProductSearchRepository.java`
- ⚠️ ใน `ProductVariant.java` คอลัมน์สต็อกตั้งเป็น `insertable=false, updatable=false` เพื่อไม่ให้ JPA เขียนทับค่าที่ native SQL เพิ่งแก้ไป

**ลองทำ:** ใส่ `logging.level.org.hibernate.SQL: debug` ใน `application-dev.yml` แล้วกดใช้เว็บดู จะเห็น SQL ทุกคำสั่งที่ JPA ส่งไป

---

## Phase 2: ชั้น Web (3–4 วัน)

### 5. Spring MVC
| แนวคิด | ดูที่ไหน |
|---|---|
| `@Controller` คืนค่าเป็น**ชื่อ template** ส่วน `@RestController` คืน JSON | `catalog/web/CatalogController.java` |
| `@GetMapping`/`@PostMapping`, `@PathVariable`, `@RequestParam`, การ bind query string เข้า record | `CatalogController.Refinements` |
| `Model` คือของที่ส่งให้ template, `"redirect:/..."` | `ordering/web/CheckoutController.java` |
| **Post/Redirect/Get + flash attribute** | `common/web/Flash.java` |
| **`@ControllerAdvice`**: จับ exception ทั้งแอป และใส่ model attribute ให้ทุกหน้า | `common/web/GlobalExceptionHandler.java`, `site/LayoutModelAdvice.java` |
| `@AuthenticationPrincipal`: ดึง user ที่ login อยู่ | ทุก controller ฝั่ง account และ admin |

### 6. Validation (Bean Validation)
- ใส่ annotation `@NotBlank`, `@Pattern`, `@Size` บน form class แล้วใช้ `@Valid @ModelAttribute` คู่กับ `BindingResult` ใน controller
- ข้อความ error ใช้รูปแบบ `{validation.required}` ซึ่งดึงมาจาก `messages.properties`
- อ่าน `identity/application/AddressForm.java` → `AccountController.createAddress()` → `account/address-form.html` (ดู `th:errors`)
- error ทางธุรกิจไม่ได้ใช้ Bean Validation แต่ใช้ exception hierarchy ใน `common/error/*` ซึ่งเก็บ message key ไว้ แล้ว `GlobalExceptionHandler` แปลงเป็น toast

### 7. Thymeleaf
| ไวยากรณ์ | ความหมาย |
|---|---|
| `${...}` | ค่าจาก model (ใช้ SpEL) |
| `*{...}` | field ของ `th:object` ใช้ในฟอร์ม |
| `#{...}` | ข้อความจาก messages.properties |
| `@{...}` | สร้าง URL |
| `~{...}` | อ้างถึง fragment |
| `@thaiTime.format(..)` | เรียก method ของ Spring bean ได้โดยตรง |

ลำดับที่แนะนำให้อ่าน:
1. `layouts/storefront.html` ดูว่า layout dialect ทำงานอย่างไร
2. `fragments/product-card.html` ดู fragment ที่รับพารามิเตอร์
3. `storefront/plp.html` ดู `th:each`, `th:if`, `th:classappend`
4. `auth/register.html` ดูฟอร์มที่ใช้ `th:object`/`th:field`

⚠️ **กับดักที่เจอจริงในโปรเจกต์นี้**
- `th:replace` ทำงาน**ก่อน** `th:each`/`th:if` ถ้าอยู่บน tag เดียวกัน วิธีแก้คือห่อด้วย `<th:block th:each>`
- ถ้า key ของ map เป็นตัวแปร ให้ใช้ `map.get(key)` ไม่ใช่ `map[key]`
- `th:on*` (เช่น `th:onclick`) ใส่ string ไม่ได้ ให้ใช้ `data-*` แทน

### 8. HTMX + Alpine (ไม่ใช่ Spring แต่เป็นตัวต่อ UI)
- **HTMX:** element ส่ง request ไป server แล้วเอา HTML ที่ได้กลับมาแปะแทนบางส่วนของหน้า controller ตรวจ header `HX-Request` ถ้าเป็น request จาก HTMX ก็คืนแค่ fragment
  - การทำงานของ filter: ฟอร์ม `#filter-form` ใน `plp.html` คู่กับ `CatalogController.listing()`
  - การอัปเดตตัวเลขตะกร้าที่ header โดยไม่ต้องโหลดหน้า: `hx-swap-oob` ใน `fragments/bag.html`
  - การส่ง CSRF token ไปกับทุก HTMX request: `static/js/app.js`
- **Alpine:** state เล็กๆ ฝั่ง client เช่น เปิดหรือปิดเมนู หรือไซซ์ที่เลือกอยู่ ใช้ `x-data`, `@click`, `x-show` ดูตัวอย่างที่ `buyBox` ใน `storefront/pdp.html`

---

## Phase 3: Spring Security (2 วัน)

เรื่องนี้เข้าใจยากที่สุดใน Spring ให้อ่านตามลำดับนี้

1. **Filter chain:** ทุก request วิ่งผ่าน filter หลายตัว (CSRF, session, login, authorization) ก่อนจะถึง controller
2. `config/SecurityConfig.java` ประกอบด้วย `authorizeHttpRequests` (path ไหนต้องมี role อะไร), `formLogin` และ `logout`
3. **ระบบรู้ได้อย่างไรว่าใครกำลัง login:** `UserService.loadUserByUsername()` (implement `UserDetailsService`) → `common/security/ShopUserPrincipal.java` → ตรวจรหัสผ่านด้วย BCrypt
4. **หลัง login:** `config/LoginSuccessHandler.java` รวมตะกร้า guest เข้าบัญชี และกันไม่ให้ redirect ออกไปเว็บอื่น
5. **Login ด้วยโค้ดแทนฟอร์ม** (หลังสมัครสมาชิก): `identity/web/AuthController.register()`
6. **CSRF:** Thymeleaf ใส่ hidden input ให้อัตโนมัติเมื่อใช้ `th:action` ส่วน HTMX ใส่ผ่าน header
7. ⚠️ **Security ระดับ path ไม่พอ** ต้องตรวจความเป็นเจ้าของใน service ด้วย ดู `OrderQueryService.getForCustomer()` ซึ่งตอบ 404 ถ้าไม่ใช่ออเดอร์ของคนนั้น

---

## Phase 4: Ops, งานเบื้องหลัง, Test (2–3 วัน)

| เรื่อง | ต้องเข้าใจอะไร | ไฟล์ |
|---|---|---|
| **Actuator** | endpoint สำหรับ ops เช่น `/actuator/health` (liveness/readiness ให้ Docker/K8s ใช้) เปิดแค่ `health` กับ `info` ส่วนที่เหลือเปิดให้ ADMIN เท่านั้น เพราะ endpoint อย่าง env หรือ beans ทำให้ข้อมูลภายในรั่วได้ | `application.yml` ส่วน `management.*`, `SecurityConfig` |
| **Scheduling** | `@EnableScheduling` + `@Scheduled` และ `TransactionTemplate` สำหรับกรณีที่ต้องเปิด transaction เป็นช่วงๆ เอง | `OrderExpiryService.java`, `CartService.purgeStaleGuestCarts()` |
| **Testcontainers + `@ServiceConnection`** | ตอนรัน test จะเปิด Postgres จริงใน Docker แล้ว Boot ต่อ DataSource ให้เอง ไม่ต้องตั้ง URL | `test/.../support/TestcontainersConfiguration.java` |
| **`@SpringBootTest` + context caching** | ทุก test ที่ใช้ config เดียวกันจะใช้ Spring context ร่วมกัน (สตาร์ทครั้งเดียว) | `support/IntegrationTest.java` |
| **เปลี่ยน bean ใน test** | `@Primary MutableClock` ใช้แทน `Clock` จริง ทำให้ test เลื่อนเวลาเองได้ | `IntegrationTest.Config`, `OrderLifecycleIntegrationTest` |
| **MockMvc + spring-security-test** | `user(principal)` จำลองว่า login แล้ว และ `csrf()` ใส่ token ให้ | `web/WebSecurityIntegrationTest.java` |
| **Concurrency test** | ใช้ `CountDownLatch` ปล่อยหลาย thread พร้อมกัน | `ordering/ConcurrencyIntegrationTest.java` |
| **Spring Modulith** | package ระดับบนสุดแต่ละตัวคือ module, ส่วนที่ module อื่นเรียกได้คือ `@NamedInterface` ใน `package-info.java`, และ `verify()` จะ fail ถ้ามีการเรียกข้ามเส้น | `ModularityTest.java`, `*/application/package-info.java` |

---

## ลำดับอ่านโค้ด: ไล่ตาม request จริง 3 เส้นทาง

หลังผ่าน Phase 0–2 แล้ว ให้ตั้ง breakpoint ใน IDE แล้วกดใช้งานในเว็บตามเส้นทางนี้ อ่านคู่กับ [05-sequence-diagrams](05-sequence-diagrams.md) เพราะ diagram วาดตามโค้ดชุดนี้

**เส้นทาง A: ใส่ตะกร้า (อ่านง่าย ได้เห็น MVC + HTMX)**
`pdp.html` (ฟอร์ม `hx-post`) → `BagController.add()` → `CartService.addItem()` → `CatalogLookupService.snapshots()` → `ProductSearchRepository` (JdbcClient) → entity `Cart` → คืน fragment `bag :: drawerWithCount`

**เส้นทาง B: สั่งซื้อ (หัวใจของระบบ)**
`CheckoutController.place()` → `CheckoutService.placeOrder()`
- เช็กว่า token นี้เคยใช้แล้วหรือยัง (idempotency)
- `InventoryService.reserve()` → `StockRepository.reserve()` ซึ่งคือ conditional UPDATE
- `Order.place()` สร้าง aggregate
- บันทึก `Payment.pending()`

**เส้นทาง C: แอดมินยืนยันสลิป (locking + state machine)**
`AdminOrderController.verify()` → `PaymentService.verify()`
- `OrderSupport.lockForAdmin()` ล็อกแถวด้วย `FOR UPDATE` และเช็ก version
- `Order.markPaid()` ซึ่งเรียก `transitionTo()` ไปตรวจกับ `OrderStatus.canTransitionTo()`
- `inventory.commit()`

---

## M0 แต่ละข้อคืออะไร

| ข้อใน M0 | คืออะไร | ไฟล์ |
|---|---|---|
| Init Spring Boot + starters | dependency ชุดสำเร็จรูป แต่ละตัวพก auto-config มาด้วย | `pom.xml` (ใช้ start.spring.io สร้าง) |
| Lombok? | **ไม่ได้ใช้** เพราะ Java 21 มี `record` แล้ว และ getter ที่เขียนเองอ่านง่ายกว่าตอนเรียน | – |
| docker-compose + `application-dev.yml` | Postgres สำหรับ dev; yml ของ dev ใส่บัญชีแอดมินและปิด template cache | `docker-compose.yml`, `application-dev.yml` |
| Testcontainers base class | ดู Phase 4 | `support/IntegrationTest.java` |
| `Money` VO + converter | ห่อ `BigDecimal` ไว้ไม่ให้ใช้ `double` กับเงิน แล้วให้ JPA แปลงเป็น `numeric` ให้อัตโนมัติ | `common/money/*` |
| `BusinessException` hierarchy | exception ที่ผู้ใช้ควรเห็น โดยเก็บ message key แทนข้อความ | `common/error/*` |
| `GlobalExceptionHandler` | request ปกติได้ flash แล้ว redirect กลับ; request จาก HTMX ได้ 422 + toast | `common/web/GlobalExceptionHandler.java` |
| `Clock` bean | inject เวลาเข้ามาแทนการเรียก `Instant.now()` ทำให้ test เลื่อนเวลาได้ | `common/time/TimeConfig.java` |
| Layout + Tailwind + HTMX/Alpine | layout หลัก, CSS ที่ build ด้วย Tailwind CLI แล้ว commit ไว้, และไฟล์ JS ที่เก็บไว้ในโปรเจกต์ | `layouts/*`, `Makefile`, `static/js/*` |
| GitHub Actions | รัน `./mvnw verify` ทุกครั้งที่ push | `.github/workflows/ci.yml` |

---

## แบบฝึกหัด (เรียงจากง่ายไปยาก ทำในโปรเจกต์นี้ได้เลย)

- [ ] **1. เพิ่มฟิลด์ "สี" ให้สินค้า:** เขียน migration `V6__` → แก้ entity → ฟอร์มแอดมิน → แสดงใน PDP ได้ฝึก Flyway, JPA, Validation และ Thymeleaf ครบในงานเดียว
- [ ] **2. ปุ่ม "Export ออเดอร์เป็น CSV" ในหลังร้าน:** สร้าง endpoint ที่คืน `ResponseEntity<byte[]>` แทน template
- [ ] **3. ตั้งค่า "ส่งฟรีเมื่อยอดถึง" ใหม่:** แก้ใน `application.yml` แล้วเขียน unit test ให้ `PricingService`
- [ ] **4. เพิ่ม status ใหม่ `RETURNED`:** แก้ state machine แล้วดูว่า `OrderStatusTest` fail ตรงไหน
- [ ] **5. ทำ rate limit หน้า login:** ฝึกเขียน filter ของ Spring Security เอง

---

## แหล่งอ่าน

| หัวข้อ | แหล่ง |
|---|---|
| Core + Boot | หนังสือ **"Spring Start Here"** (Laurențiu Spilcă) เหมาะกับคนที่เขียน Java เป็นแล้ว และ Spring Boot Reference ที่ docs.spring.io |
| เริ่มทีละเรื่อง | spring.io/guides ได้แก่ *Serving Web Content with Spring MVC*, *Accessing Data with JPA*, *Validating Form Input*, *Securing a Web Application*, *Testing the Web Layer* |
| JPA ลึกๆ | บล็อกของ Vlad Mihalcea (persistence context, N+1, locking) และหนังสือ *High-Performance Java Persistence* |
| Thymeleaf | thymeleaf.org: *Using Thymeleaf* และ *Thymeleaf + Spring* (อ่านแค่ส่วนแรกก็พอ) |
| Security | หนังสือ *Spring Security in Action* (Spilcă) และหน้า Architecture ใน reference docs |
| อื่นๆ | เอกสารของ Flyway, Testcontainers (Java), htmx.org/docs และ Baeldung สำหรับค้นเรื่องเฉพาะจุด |

⚠️ **เรื่องเวอร์ชัน:** โปรเจกต์นี้ใช้ Spring Boot 4 / Spring Framework 7 / Security 7 แต่ tutorial เก่าจำนวนมากใช้ API ที่เลิกใช้แล้ว ถ้าเจอ `WebSecurityConfigurerAdapter`, `javax.*` (ปัจจุบันเป็น `jakarta.*`) หรือ `antMatchers` แปลว่าเป็นเนื้อหาเก่า ให้ดูโค้ดในโปรเจกต์นี้เป็นตัวอย่างแทน
