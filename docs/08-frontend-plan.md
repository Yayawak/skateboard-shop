# 08 — Frontend Plan (Thymeleaf + HTMX + Alpine + Tailwind)

> Reference: **preduce.com** (โครงข้อมูลร้านสเกตไทย) × **nike.com** (UX ช้อป) → **ดีไซน์ของเราเอง** ([ADR-010](10-decisions.md#adr-010--storefront-reference--design-direction))
> ห้ามใช้โลโก้/รูป/ข้อความของทั้งสองเว็บ — ใช้เป็นแรงบันดาลใจด้านโครงสร้างและพฤติกรรมเท่านั้น

## 1. Design Direction — "Concrete & Safety Orange"

| Token | ค่า | ใช้ที่ |
|---|---|---|
| `ink` | `#111111` | ตัวหนังสือหลัก, ปุ่มหลัก (Nike-style ปุ่มดำมน) |
| `concrete-50/100/200` | `#F5F5F3` / `#ECECE8` / `#D9D9D4` | พื้นหลังการ์ดสินค้า, section สลับ |
| `paper` | `#FFFFFF` | พื้นหลังหลัก |
| `accent` | `#FF5A1F` (Safety Orange) | ป้าย SALE/NEW, ลิงก์ hover, badge ตะกร้า, CTA รอง |
| `success` / `danger` | `#1F9D55` / `#D93025` | สถานะ, error |
| Display font | **Anton** (หรือ Oswald) — UPPERCASE หัวข้อใหญ่ | Hero, section title ("NEW DROPS") |
| Body font | **IBM Plex Sans Thai** | ทุกอย่าง รองรับไทย/อังกฤษสวย |
| Radius | ปุ่ม `rounded-full`, การ์ด `rounded-none` (ภาพเต็ม edge แบบ Nike) | |
| Grid | max-w `1440px`, gutter 16 (mobile) / 48 (desktop); PLP 2 col (mobile) / 3 col (desktop) | |

**ต่างจาก Preduce อย่างไร**: Preduce = header ขาว + แถบเมนูดำเต็มจอ + hero กรอบกลาง → **เรา** = header เดียวแบบ sticky โปร่ง (Nike) + hero **เต็มจอ edge-to-edge** + ตัวหนังสือ condensed ใหญ่ทับภาพ + สติกเกอร์สีส้มเอียง ๆ แบบ deck graphic
**ต่างจาก Nike อย่างไร**: มี mega menu **แบรนด์** (ร้านสเกต multi-brand), section **Shop by Width**, **Collab strip**, ภาษาไทยเป็นกันเอง

## 2. Sitemap

```mermaid
flowchart TB
    home["/ Home"]
    home --> plp["/c/{cat} PLP"]
    home --> brands["/brands A–Z"] --> brand["/brands/{slug}"]
    home --> sale["/sale"] & newin["/new"]
    home --> search["/search?q="]
    plp & brand & sale & newin & search --> pdp["/p/{slug} PDP"]
    pdp --> qv(["Quick view modal"])
    pdp --> bag["/bag + Drawer"]
    bag --> login["/login · /register"]
    login --> checkout["/checkout 🔒"]
    bag --> checkout
    checkout --> pay["/orders/{no}/pay 🔒"]
    pay --> acc["/account/orders/{no} 🔒"]
    account["/account 🔒"] --> orders["/account/orders"] --> acc
    account --> addr["/account/addresses"]
    account --> profile["/account/profile"]
    home --> pages["/pages/how-to-order · faq · shipping · contact · about"]
```

## 3. Guest vs Customer — ต่างกันตรงไหน

| Element | Guest (unauthed) | Customer (authed) |
|---|---|---|
| Header ขวา | `เข้าสู่ระบบ` · `สมัครสมาชิก` | `สวัสดี, Jay ▾` → คำสั่งซื้อ / ที่อยู่ / โปรไฟล์ / ออกจากระบบ |
| Bag | cookie cart, ใช้ได้เต็มที่ | DB cart, sync ทุกอุปกรณ์ |
| Bag → "ชำระเงิน" | ไป `/login?continue=/checkout` (หน้า login มีข้อความ "เข้าสู่ระบบเพื่อชำระเงิน · ตะกร้าของคุณจะถูกเก็บไว้") | ไป `/checkout` ตรง |
| PDP | ปกติ | ปกติ (+ Favorites ใน Later) |
| Footer/Account links | ซ่อน | แสดง "คำสั่งซื้อของฉัน" |
| Banner แจ้งเตือนบนสุด | "ส่งฟรีเมื่อซื้อครบ ฿2,500" | ถ้ามีออเดอร์รอชำระ: "คุณมีคำสั่งซื้อรอชำระ SK-… เหลือ 5 ชม. → ชำระเลย" |

## 4. Page Specs & Wireframes

### 4.1 Global Header + Mega Menu
```
┌──────────────────────────────────────────────────────────────────────────────┐
│ ส่งฟรีเมื่อซื้อครบ ฿2,500  ·  สั่งก่อนบ่ายสองส่งวันนี้                     (promo bar) │
├──────────────────────────────────────────────────────────────────────────────┤
│ [LOGO]   NEW  SKATEBOARDS  PARTS  SHOES  APPAREL  BRANDS  SALE   🔍[ค้นหา…]  👤  🛒(2) │
└──────────────────────────────────────────────────────────────────────────────┘
 hover "PARTS" → mega menu เต็มกว้าง:
┌──────────────────────────────────────────────────────────────────────────────┐
│ TRUCKS        WHEELS          BEARINGS     HARDWARE      │  [ภาพ campaign]   │
│ Independent   Spitfire        Bones        Grip Tape     │  "NEW WHEELS IN"  │
│ Thunder       Bones Wheels    Bronson      Bolts         │                   │
│ Venture       Ricta           ดูทั้งหมด →    Risers        │                   │
└──────────────────────────────────────────────────────────────────────────────┘
 hover "BRANDS" → POPULAR (โลโก้ grid 12 แบรนด์ featured) + A–Z ลิงก์ + "ดูทุกแบรนด์ →"
```
- Sticky, ซ่อนตอน scroll ลง/แสดงตอน scroll ขึ้น (Alpine) · Mobile: hamburger → drawer เมนูแบบ drill-down (Nike)
- Search: กดแล้วขยายเต็ม header, HTMX `hx-trigger="keyup changed delay:300ms"` แสดง suggestion 5 รายการ

### 4.2 Home `/`
```
┌──────────────────────────────────────────────────────────────────────────────┐
│ HERO (เต็มจอ edge-to-edge, รูป/วิดีโอ loop, carousel จาก banners)              │
│   NEW DROPS                                                                  │
│   BAKER × DEATHWISH                 [ ช้อปเลย ]  [ ดูทั้งหมด ]                   │
│                                                ● ○ ○                         │
├──────────────────────────────────────────────────────────────────────────────┤
│ SHOP BY CATEGORY   (tiles 4 ช่อง ภาพใหญ่ + ชื่อ condensed ทับ)                  │
│ [DECKS] [COMPLETES] [WHEELS] [SHOES]                                         │
├──────────────────────────────────────────────────────────────────────────────┤
│ สินค้าแนะนำ / FEATURED                                    ‹ ›  ดูทั้งหมด     │
│ [card][card][card][card][card]   ← horizontal scroll-snap (mobile)          │
├──────────────────────────────────────────────────────────────────────────────┤
│ SHOP BY WIDTH  (เฉพาะ Deck)   ( 7.75" ) ( 8.0" ) ( 8.25" ) ( 8.5" ) ( 8.75"+ )│
├──────────────────────────────────────────────────────────────────────────────┤
│ COLLAB STRIP — 2–3 banner แนวนอน (เช่น "SHOP × LOCAL ARTIST")                │
├──────────────────────────────────────────────────────────────────────────────┤
│ NEW ARRIVALS  grid 8 ชิ้น                                                    │
├──────────────────────────────────────────────────────────────────────────────┤
│ POPULAR BRANDS  โลโก้ grayscale → hover สี                                   │
├──────────────────────────────────────────────────────────────────────────────┤
│ LATEST NEWS (Later — ซ่อนถ้าไม่มี posts) · IG @shop (ลิงก์)                   │
├──────────────────────────────────────────────────────────────────────────────┤
│ FOOTER: ช่วยเหลือ (วิธีสั่งซื้อ, FAQ, การจัดส่ง, ติดต่อ) · เกี่ยวกับเรา · Social │
│         · Newsletter (Later) · © · Privacy · Terms                           │
└──────────────────────────────────────────────────────────────────────────────┘
```

### 4.3 Product Card (fragment `product-card.html`)
```
┌─────────────────┐
│ [NEW]      ♡(L) │  ← สติกเกอร์ส้มเอียง: NEW / SALE -20% / เหลือ 2
│                 │
│   ภาพบนพื้น      │  hover: สลับเป็นรูปที่ 2 + ปุ่ม "Quick View"
│   concrete-50   │
└─────────────────┘
 Baker
 Brand Logo Deck
 8.0" · 8.25" · 8.5"        ← option ที่มีของ
 ฿2,190  ~~฿2,590~~
```

### 4.4 PLP `/c/{slug}` (Nike pattern)
```
 Parts / Wheels (128)                         [ซ่อนตัวกรอง ⇤]   เรียง: ใหม่ล่าสุด ▾
┌───────────────┬──────────────────────────────────────────────────────────────┐
│ หมวดย่อย       │ [card] [card] [card]                                         │
│  · Street     │ [card] [card] [card]                                         │
│  · Cruiser    │ ...                                                          │
│ แบรนด์ ▾       │                                                              │
│  ☐ Spitfire   │                                                              │
│  ☐ Bones      │                                                              │
│ ขนาด ▾         │                                                              │
│  (52)(53)(54) │                                                              │
│ ราคา ▾         │                                                              │
│ ☐ มีของเท่านั้น │              [ โหลดเพิ่ม ] (hx-get page=2, hx-swap=beforeend) │
└───────────────┴──────────────────────────────────────────────────────────────┘
```
- ทุก filter = `hx-get` + `hx-push-url` (URL แชร์ได้: `/c/wheels?brand=spitfire&opt=53mm`)
- Mobile: ปุ่ม "ตัวกรอง" → bottom sheet เต็มจอ + "ดูผลลัพธ์ (24)"

### 4.5 PDP `/p/{slug}`
```
┌──────────────────────────────────────────┬───────────────────────────────────┐
│ [thumb]  ┌──────────────────────────┐    │ Baker                             │
│ [thumb]  │                          │    │ BRAND LOGO DECK                   │
│ [thumb]  │      ภาพใหญ่ (zoom)       │    │ ฿2,190  ~~฿2,590~~  SALE          │
│ [thumb]  │                          │    │                                   │
│          └──────────────────────────┘    │ เลือกหน้ากว้าง        คู่มือเลือกไซซ์ │
│                                          │ ┌──────┐┌──────┐┌──────┐┌──────┐  │
│                                          │ │ 8.0" ││8.25" ││ 8.5" ││ 8.75"│  │
│                                          │ └──────┘└──────┘└──────┘└╌╌╌╌╌╌┘  │
│                                          │                       (หมด=ขีดฆ่า) │
│                                          │ ⚠ เหลือเพียง 2 ชิ้น                │
│                                          │ [      เพิ่มลงตะกร้า      ] (ดำ)   │
│                                          │ ▸ รายละเอียดสินค้า                  │
│                                          │ ▸ การจัดส่ง & ค่าส่ง (สินค้าทรงยาว) │
│                                          │ ▸ วิธีสั่งซื้อ / โอนเงิน             │
├──────────────────────────────────────────┴───────────────────────────────────┤
│ YOU MAY ALSO LIKE (หมวดเดียวกัน / แบรนด์เดียวกัน)                              │
└──────────────────────────────────────────────────────────────────────────────┘
```
- ไม่เลือก size แล้วกดเพิ่ม → size grid กรอบแดง + "กรุณาเลือกหน้ากว้าง" (Nike behavior)
- Mobile: gallery เป็น swipe carousel, ปุ่ม Add to Bag sticky ด้านล่าง

### 4.6 Bag Drawer + `/bag`
```
                                     ┌───────────────────────────────┐
                                     │ ✓ เพิ่มลงตะกร้าแล้ว         ✕ │
                                     │ [img] Brand Logo Deck         │
                                     │       8.25" · ฿2,190          │
                                     │ ─────────────────────────────  │
                                     │ [ ดูตะกร้า (2) ]  [ ชำระเงิน ]  │
                                     └───────────────────────────────┘
/bag:  รายการ (รูป, ชื่อ, option, จำนวน − 1 +, ลบ) | สรุป: ยอดสินค้า, ค่าส่งโดยประมาณ,
       progress bar "อีก ฿310 ส่งฟรี", [ ชำระเงิน ]  · แจ้งเตือนต่อรายการถ้าราคาเปลี่ยน/ของหมด
```

### 4.7 Checkout `/checkout` 🔒 (หน้าเดียว, ลดสิ่งรบกวน — ซ่อน mega menu)
```
┌─────────────────────────────────────────────┬──────────────────────────────┐
│ 1 ที่อยู่จัดส่ง                                │ สรุปคำสั่งซื้อ                 │
│   ◉ Jay · 08x… · บางนา กทม. 10260 (ค่าเริ่มต้น)│ [img] Deck 8.25" ×1  2,190   │
│   ○ ที่ทำงาน …                                │ [img] Wheels 53mm ×1 1,650   │
│   + เพิ่มที่อยู่ใหม่ (HTMX inline form)          │ ยอดสินค้า          3,840      │
│ 2 การจัดส่ง                                   │ ค่าส่ง (สินค้าทรงยาว)   ฟรี   │
│   ขนส่งมาตรฐาน 2–4 วันทำการ                    │ รวม             ฿3,840       │
│ 3 การชำระเงิน                                 │                              │
│   ◉ โอนเงิน / PromptPay (แนบสลิปหลังสั่ง)      │ [  ยืนยันคำสั่งซื้อ  ]         │
└─────────────────────────────────────────────┴──────────────────────────────┘
```

### 4.8 Pay `/orders/{no}/pay` 🔒
QR PromptPay ใหญ่ + เลขบัญชี (ปุ่มคัดลอก) + ยอด ฿3,840.00 + countdown "เหลือ 23:41:10" + ฟอร์มอัปโหลด (drag & drop, preview) + เวลาโอน + ยอดที่โอน → สถานะเปลี่ยนเป็น "กำลังตรวจสอบ" แบบ HTMX

### 4.9 Account
- `/account/orders`: การ์ดต่อออเดอร์ (เลข, วันที่, รูปสินค้า thumbnail, ยอด, ป้ายสถานะ) + filter "กำลังดำเนินการ / สำเร็จ / ยกเลิก"
- `/account/orders/{no}`: **Timeline 5 ขั้น** (สั่งซื้อ → ชำระเงิน → เตรียมจัดส่ง → จัดส่ง → สำเร็จ), กล่อง tracking (carrier logo, เลข + คัดลอก, ปุ่ม "ติดตามพัสดุ ↗"), รายการ, ที่อยู่, ปุ่มยกเลิก (ถ้าทำได้)
- `/account/addresses`, `/account/profile`

### 4.10 Auth pages
Layout `auth.html` (ไม่มี mega menu) — form เรียบ กว้าง 400px, ภาพสเกตด้านซ้ายบน desktop · Register: ชื่อ, อีเมล, รหัสผ่าน, ยอมรับเงื่อนไข/PDPA

## 5. Admin UI (Back-office)

```
┌────────────┬─────────────────────────────────────────────────────────────────┐
│ [LOGO] Admin│ คำสั่งซื้อ                                 🔍 เลขออเดอร์/อีเมล/เบอร์ │
│            ├─────────────────────────────────────────────────────────────────┤
│ ▣ Dashboard │ [รอตรวจสลิป 3] [รอแพ็ก 5] [รอส่ง 2] [จัดส่งแล้ว] [สำเร็จ] [ยกเลิก] │
│ ▣ คำสั่งซื้อ  │ ┌──────────┬──────────┬────────┬───────┬──────────┬──────────┐ │
│ ▣ สินค้า     │ │ เลขที่      │ ลูกค้า     │ ยอด     │ สถานะ  │ เวลา      │          │ │
│ ▣ สต็อก     │ │ SK-…7KQ2M │ Jay      │ 3,840  │ 🟠ตรวจ │ 10 นาที   │ [เปิด]   │ │
│ ▣ หมวด/แบรนด์│ └──────────┴──────────┴────────┴───────┴──────────┴──────────┘ │
│ ▣ Banner    │                                                                 │
│ ▣ ลูกค้า     │                                                                 │
└────────────┴─────────────────────────────────────────────────────────────────┘
```
- Order detail: ซ้าย = รายการ + ที่อยู่ (ปุ่มคัดลอกที่อยู่สำหรับวางในเว็บขนส่ง ⭐) + timeline · ขวา = **Action panel ตามสถานะ** (แสดงเฉพาะปุ่มที่ทำได้) + สลิป (คลิก zoom)
- Dashboard: KPI cards, ตาราง "ต้องทำวันนี้", low-stock list
- ใช้ component ชุดเดียวกัน (Tailwind) แต่โทนเรียบ ความหนาแน่นสูง, desktop-first (แต่ใช้บนมือถือได้ — เจ้าของร้านมักตรวจสลิปจากมือถือ)

## 6. Thymeleaf Component Kit (fragments)

| Fragment | Params | ใช้ที่ |
|---|---|---|
| `fragments/header :: header` | – | ทุกหน้า storefront |
| `fragments/product-card :: card(p)` | `ProductCardView` | home, PLP, related |
| `fragments/price :: price(price, compareAt)` | | card, PDP, bag |
| `fragments/size-grid :: grid(variants)` | | PDP, quick view |
| `fragments/bag :: drawer(cart)` / `:: count(n)` | | header (oob) |
| `fragments/status :: badge(status)` | | account, admin |
| `fragments/timeline :: order(order)` | | account, admin |
| `fragments/form :: field(name, label, type)` | | ทุกฟอร์ม (แสดง error) |
| `fragments/pagination :: pager(page)` | | admin tables |
| `fragments/toast :: container` | | layout |

## 7. ลำดับงาน M6
1. Design tokens + Tailwind config + fonts + header/footer + mega menu (data จาก `NavigationService` cache)
2. Product card + PLP + filter (HTMX) + mobile bottom sheet
3. PDP + size grid + gallery + Add to Bag + drawer
4. Home (banners, featured, by category, by width, brands, new arrivals)
5. Bag page + Checkout + Pay page + Order detail timeline
6. Auth pages + Account pages
7. Static pages (How to order, FAQ, Shipping, Contact, About)
8. Polish: loading states (`htmx-indicator`), empty states, 404, Lighthouse ≥ 85 mobile
