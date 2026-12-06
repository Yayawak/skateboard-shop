package com.skateshop.site;

import com.skateshop.cart.application.CartRef;
import com.skateshop.cart.application.CartService;
import com.skateshop.catalog.application.BannerView;
import com.skateshop.catalog.application.CatalogQueryService;
import com.skateshop.catalog.application.ProductAdminService;
import com.skateshop.catalog.application.ProductForm;
import com.skateshop.catalog.application.TaxonomyAdminService;
import com.skateshop.catalog.domain.ShippingClass;
import com.skateshop.identity.application.AddressForm;
import com.skateshop.identity.application.AddressService;
import com.skateshop.identity.application.RegistrationForm;
import com.skateshop.identity.application.UserService;
import com.skateshop.inventory.application.InventoryService;
import com.skateshop.ordering.application.CheckoutService;
import com.skateshop.ordering.application.FulfillmentService;
import com.skateshop.ordering.application.PaymentService;
import com.skateshop.ordering.domain.Carrier;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Dev profile only: fills an empty database with a believable shop — categories, brands, ~30 products with variants
 * and stock, home banners, a demo customer and orders in every status. Everything goes through the real application
 * services, so the seed also exercises the business rules.
 */
@Component
@Profile("dev")
@Order(10)
class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);
    static final String DEMO_EMAIL = "jay@example.com";
    static final String DEMO_PASSWORD = "skate1234";

    private final TaxonomyAdminService taxonomy;
    private final ProductAdminService products;
    private final CatalogQueryService catalog;
    private final InventoryService inventory;
    private final UserService users;
    private final AddressService addresses;
    private final CartService carts;
    private final CheckoutService checkout;
    private final PaymentService payments;
    private final FulfillmentService fulfillment;
    private final JdbcClient jdbc;

    private final Map<String, Long> categoryIds = new HashMap<>();
    private final Map<String, Long> brandIds = new HashMap<>();
    private Long adminId;

    DevDataSeeder(TaxonomyAdminService taxonomy, ProductAdminService products, CatalogQueryService catalog,
                  InventoryService inventory, UserService users, AddressService addresses, CartService carts,
                  CheckoutService checkout, PaymentService payments, FulfillmentService fulfillment, JdbcClient jdbc) {
        this.taxonomy = taxonomy;
        this.products = products;
        this.catalog = catalog;
        this.inventory = inventory;
        this.users = users;
        this.addresses = addresses;
        this.carts = carts;
        this.checkout = checkout;
        this.payments = payments;
        this.fulfillment = fulfillment;
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        long existing = jdbc.sql("SELECT count(*) FROM categories").query(Long.class).single();
        if (existing > 0) {
            return;
        }
        log.info("Seeding dev data…");
        adminId = jdbc.sql("SELECT id FROM users WHERE role = 'ADMIN' ORDER BY id LIMIT 1").query(Long.class)
                .optional().orElse(null);
        seedCategories();
        seedBrands();
        seedProducts();
        seedBanners();
        catalog.evictNavigation();
        seedCustomerAndOrders();
        log.info("Dev data ready — customer {} / {}", DEMO_EMAIL, DEMO_PASSWORD);
    }

    private void seedCategories() {
        root("Skateboards", "skateboards", 1, new String[][] {
                {"Decks", "decks"}, {"Completes", "completes"}, {"Cruisers", "cruisers"}});
        root("Parts", "parts", 2, new String[][] {
                {"Trucks", "trucks"}, {"Wheels", "wheels"}, {"Bearings", "bearings"}, {"Hardware", "hardware"},
                {"Grip Tape", "grip-tape"}});
        root("Shoes", "shoes", 3, new String[0][]);
        root("Apparel", "apparel", 4, new String[][] {
                {"T-Shirts", "tees"}, {"Hoodies", "hoodies"}, {"Hats", "hats"}});
        root("Accessories", "accessories", 5, new String[][] {
                {"Wax & Tools", "wax-tools"}, {"Bags", "bags"}});
    }

    private void root(String name, String slug, int order, String[][] children) {
        Long id = taxonomy.saveCategory(null, name, slug, null, order);
        categoryIds.put(slug, id);
        int i = 0;
        for (String[] child : children) {
            categoryIds.put(child[1], taxonomy.saveCategory(null, child[0], child[1], id, ++i));
        }
    }

    private void seedBrands() {
        String[][] brands = {
                {"SLAB", "true"}, {"Baker", "true"}, {"Santa Cruz", "true"}, {"Element", "false"},
                {"Polar", "true"}, {"Independent", "true"}, {"Thunder", "false"}, {"Venture", "false"},
                {"Spitfire", "true"}, {"Bones", "true"}, {"Ricta", "false"}, {"Vans", "true"},
                {"Thrasher", "true"}, {"Dime", "false"}, {"Mob Grip", "false"}, {"Creature", "false"}};
        for (String[] b : brands) {
            brandIds.put(b[0], taxonomy.saveBrand(null, b[0], Boolean.parseBoolean(b[1]), null));
        }
    }

    /** name, brand, category, option name, options, price, compareAt, shipping, featured, daysOld, stock per option */
    private record Seed(String name, String brand, String category, String optionName, String[] options, int price,
                        Integer compareAt, ShippingClass shipping, boolean featured, int daysOld, int[] stock,
                        String description) {}

    private void seedProducts() {
        List<Seed> seeds = new ArrayList<>();
        String[] widths = {"8.0\"", "8.25\"", "8.5\""};
        String deckDesc = "เมเปิ้ลแคนาดา 7 ชั้น กดด้วยกาวเกรดพรีเมียม เด้งดี ทนทาน คอนเคฟกลาง ๆ เหมาะทั้งสตรีทและพาร์ค";
        seeds.add(new Seed("Brand Logo Deck", "Baker", "decks", "Width", widths, 2190, null, ShippingClass.OVERSIZE, true, 3, new int[] {4, 6, 2}, deckDesc));
        seeds.add(new Seed("Screaming Hand Deck", "Santa Cruz", "decks", "Width", widths, 2390, 2690, ShippingClass.OVERSIZE, true, 12, new int[] {2, 0, 3}, deckDesc));
        seeds.add(new Seed("Concrete Jungle Deck", "SLAB", "decks", "Width", new String[] {"7.75\"", "8.0\"", "8.25\"", "8.5\"", "8.75\""}, 1690, null, ShippingClass.OVERSIZE, true, 1, new int[] {3, 8, 10, 6, 2}, deckDesc + " — แบรนด์ของร้าน ผลิตในไทย"));
        seeds.add(new Seed("Seal Deck", "Element", "decks", "Width", widths, 1990, null, ShippingClass.OVERSIZE, false, 45, new int[] {5, 5, 1}, deckDesc));
        seeds.add(new Seed("Team Wheel Deck", "Polar", "decks", "Width", new String[] {"8.25\"", "8.5\"", "8.75\""}, 2590, null, ShippingClass.OVERSIZE, true, 6, new int[] {1, 2, 0}, deckDesc));
        seeds.add(new Seed("Night Market Deck", "SLAB", "decks", "Width", widths, 1690, 1890, ShippingClass.OVERSIZE, false, 60, new int[] {0, 4, 3}, deckDesc));
        seeds.add(new Seed("Ready-to-Ride Complete", "SLAB", "completes", "Width", new String[] {"7.75\"", "8.0\"", "8.25\""}, 3490, 3990, ShippingClass.OVERSIZE, true, 8, new int[] {3, 5, 2}, "พร้อมเล่นทันที: เด็ค SLAB, ทรัค 139, ล้อ 52mm 99A, ลูกปืน ABEC 7 และกริปเทป"));
        seeds.add(new Seed("Classic Dot Complete", "Santa Cruz", "completes", "Width", new String[] {"7.8\"", "8.0\""}, 3990, null, ShippingClass.OVERSIZE, false, 30, new int[] {2, 2}, "คอมพลีทสำหรับมือใหม่ ประกอบจากโรงงาน"));
        seeds.add(new Seed("Bangkok Cruiser 29\"", "SLAB", "cruisers", null, new String[] {null}, 2890, null, ShippingClass.OVERSIZE, false, 20, new int[] {4}, "ครุยเซอร์ล้อนิ่ม 60mm 78A ไถในเมืองสบาย"));
        seeds.add(new Seed("Stage 11 Trucks (pair)", "Independent", "trucks", "Size", new String[] {"139", "144", "149"}, 3290, null, ShippingClass.STANDARD, true, 10, new int[] {3, 4, 2}, "ทรัคสุดคลาสสิก เลี้ยวดี แข็งแรง ขายเป็นคู่"));
        seeds.add(new Seed("Team Hollow Trucks (pair)", "Thunder", "trucks", "Size", new String[] {"145", "147", "148"}, 3590, null, ShippingClass.STANDARD, false, 40, new int[] {1, 2, 2}, "ฮอลโลว์คิงพินเบา เลี้ยวไว"));
        seeds.add(new Seed("V-Hollow Lights (pair)", "Venture", "trucks", "Size", new String[] {"5.2", "5.6", "5.8"}, 3190, 3490, ShippingClass.STANDARD, false, 15, new int[] {2, 0, 3}, "ทรัคทรงเตี้ย ล็อคดี"));
        seeds.add(new Seed("Formula Four Classic", "Spitfire", "wheels", "Size", new String[] {"52mm", "53mm", "54mm"}, 2190, null, ShippingClass.STANDARD, true, 4, new int[] {6, 5, 3}, "ยูรีเทนสูตร F4 99A ไม่แฟลตสปอต"));
        seeds.add(new Seed("STF V5 Sidecut", "Bones", "wheels", "Size", new String[] {"52mm", "53mm", "54mm"}, 1990, null, ShippingClass.STANDARD, false, 25, new int[] {4, 4, 1}, "ล้อสตรีท 103A ไถเร็ว"));
        seeds.add(new Seed("Naturals Wheels", "Ricta", "wheels", "Size", new String[] {"52mm", "54mm"}, 1650, 1890, ShippingClass.STANDARD, false, 50, new int[] {3, 2}, "ล้อนิ่ม 101A ซับแรงสะเทือน"));
        seeds.add(new Seed("Reds Bearings", "Bones", "bearings", null, new String[] {null}, 890, null, ShippingClass.STANDARD, true, 9, new int[] {20}, "ลูกปืนยอดนิยมตลอดกาล 8 ตัวพร้อมสเปเซอร์"));
        seeds.add(new Seed("Swiss Bearings", "Bones", "bearings", null, new String[] {null}, 2490, null, ShippingClass.STANDARD, false, 35, new int[] {2}, "ลูกปืนสวิสเกรดพรีเมียม"));
        seeds.add(new Seed("Allen Hardware 1\"", "SLAB", "hardware", null, new String[] {null}, 150, null, ShippingClass.STANDARD, false, 70, new int[] {30}, "น็อตหัวหกเหลี่ยม 8 ตัว"));
        seeds.add(new Seed("Classic Grip Tape", "Mob Grip", "grip-tape", null, new String[] {null}, 390, null, ShippingClass.STANDARD, false, 65, new int[] {25}, "กริปเทปหนึบ ระบายอากาศดี"));
        seeds.add(new Seed("Old Skool Pro", "Vans", "shoes", "Size", new String[] {"US 7", "US 8", "US 9", "US 10", "US 11"}, 3290, null, ShippingClass.STANDARD, true, 5, new int[] {1, 3, 4, 2, 1}, "รองเท้าสเก็ตรุ่นคลาสสิก พื้น PopCush"));
        seeds.add(new Seed("Sk8-Hi Pro", "Vans", "shoes", "Size", new String[] {"US 8", "US 9", "US 10"}, 3590, 3990, ShippingClass.STANDARD, false, 22, new int[] {2, 0, 2}, "หุ้มข้อ ซัพพอร์ตดี"));
        seeds.add(new Seed("Flame Logo Tee", "Thrasher", "tees", "Size", new String[] {"S", "M", "L", "XL"}, 1290, null, ShippingClass.STANDARD, true, 2, new int[] {3, 6, 5, 2}, "เสื้อยืดคอตตอน 100%"));
        seeds.add(new Seed("Concrete Logo Tee", "SLAB", "tees", "Size", new String[] {"S", "M", "L", "XL"}, 990, null, ShippingClass.STANDARD, true, 1, new int[] {4, 8, 8, 4}, "เสื้อยืดแบรนด์ร้าน สกรีนมือ"));
        seeds.add(new Seed("Classic Hoodie", "Dime", "hoodies", "Size", new String[] {"M", "L", "XL"}, 2890, 3290, ShippingClass.STANDARD, false, 18, new int[] {1, 2, 1}, "ฮู้ดผ้าหนา 400gsm"));
        seeds.add(new Seed("Skate Mag Hoodie", "Thrasher", "hoodies", "Size", new String[] {"M", "L"}, 2490, null, ShippingClass.STANDARD, false, 33, new int[] {2, 3}, "ฮู้ดดี้ลายคลาสสิก"));
        seeds.add(new Seed("6-Panel Cap", "SLAB", "hats", null, new String[] {null}, 790, null, ShippingClass.STANDARD, false, 14, new int[] {10}, "หมวกแก๊ปปรับขนาดได้"));
        seeds.add(new Seed("Curb Wax", "SLAB", "wax-tools", null, new String[] {null}, 190, null, ShippingClass.STANDARD, false, 28, new int[] {40}, "แว็กซ์ไถขอบปูน ลื่นนาน"));
        seeds.add(new Seed("Skate Tool", "Creature", "wax-tools", null, new String[] {null}, 450, null, ShippingClass.STANDARD, false, 55, new int[] {12}, "เครื่องมือ T-tool ครบในอันเดียว"));
        seeds.add(new Seed("Deck Backpack", "Santa Cruz", "bags", null, new String[] {null}, 1890, null, ShippingClass.STANDARD, false, 26, new int[] {0}, "กระเป๋าเป้มีสายรัดสเก็ตบอร์ด"));

        for (Seed s : seeds) {
            ProductForm form = new ProductForm();
            form.setName(s.name());
            form.setBrandId(brandIds.get(s.brand()));
            form.setCategoryId(categoryIds.get(s.category()));
            form.setDescription(s.description());
            form.setOptionName(s.optionName());
            form.setShippingClass(s.shipping());
            form.setFeatured(s.featured());
            List<ProductForm.VariantForm> variants = new ArrayList<>();
            String skuBase = (s.brand().replaceAll("[^A-Za-z]", "").substring(0, 3) + "-"
                    + s.name().replaceAll("[^A-Za-z0-9]", "").substring(0, Math.min(6, s.name().replaceAll("[^A-Za-z0-9]", "").length())))
                    .toUpperCase();
            for (int i = 0; i < s.options().length; i++) {
                ProductForm.VariantForm v = new ProductForm.VariantForm();
                String opt = s.options()[i];
                v.setSku(skuBase + (opt == null ? "" : "-" + opt.replaceAll("[^A-Za-z0-9.]", "")));
                v.setOptionValue(opt);
                v.setPrice(BigDecimal.valueOf(s.price() + (s.options().length > 1 && i == s.options().length - 1 && s.category().equals("decks") ? 100 : 0)));
                v.setCompareAtPrice(s.compareAt() == null ? null : BigDecimal.valueOf(s.compareAt()));
                v.setLowStockThreshold(2);
                v.setWeightGrams(s.shipping() == ShippingClass.OVERSIZE ? 1800 : 600);
                variants.add(v);
            }
            form.setVariants(variants);
            Long productId = products.create(form);
            var created = products.getForm(productId);
            for (int i = 0; i < created.getVariants().size(); i++) {
                int qty = s.stock()[i];
                if (qty > 0) {
                    inventory.receive(created.getVariants().get(i).getId(), qty,
                            BigDecimal.valueOf(Math.round(s.price() * 0.55)), "สต็อกเริ่มต้น (seed)", adminId);
                }
            }
            jdbc.sql("UPDATE products SET created_at = now() - make_interval(days => :d) WHERE id = :id")
                    .param("d", s.daysOld()).param("id", productId).update();
        }
    }

    private void seedBanners() {
        taxonomy.saveBanner(null, new BannerView(null, "FALL ’26 DROP", "NEW DECKS JUST LANDED",
                "เด็คใหม่จาก Baker, Santa Cruz และแบรนด์ร้าน SLAB เข้าแล้ว ไซซ์ 7.75\"–8.75\"",
                null, null, "/c/decks?sort=newest", "ช้อปเด็คใหม่", "DARK", 1, true), null);
        taxonomy.saveBanner(null, new BannerView(null, "HOUSE BRAND", "MADE IN BANGKOK",
                "SLAB — เด็คและเสื้อผ้าแบรนด์ร้าน ออกแบบและผลิตในไทย", null, null,
                "/brands/slab", "ดูคอลเลกชัน SLAB", "ORANGE", 2, true), null);
        taxonomy.saveBanner(null, new BannerView(null, "FREE SHIPPING", "ส่งฟรี ครบ ฿2,500",
                "ทั่วประเทศ · แพ็กกล่องยาวกันกระแทกสำหรับเด็คทุกแผ่น", null, null,
                "/pages/shipping", "อ่านเงื่อนไขการจัดส่ง", "LIGHT", 3, true), null);
    }

    private void seedCustomerAndOrders() {
        RegistrationForm reg = new RegistrationForm();
        reg.setFullName("Jay Skater");
        reg.setEmail(DEMO_EMAIL);
        reg.setPassword(DEMO_PASSWORD);
        reg.setAcceptTerms(true);
        Long userId = users.register(reg).id();
        AddressForm a = new AddressForm();
        a.setRecipientName("Jay Skater");
        a.setPhone("0812345678");
        a.setLine1("99/9 ซ.สุขุมวิท 101/1 ถ.สุขุมวิท");
        a.setSubdistrict("บางนาเหนือ");
        a.setDistrict("บางนา");
        a.setProvince("กรุงเทพมหานคร");
        a.setPostalCode("10260");
        Long addressId = addresses.create(userId, a).id();

        List<Long> variantIds = jdbc.sql("""
                SELECT v.id FROM product_variants v WHERE v.stock_on_hand - v.stock_reserved >= 3 ORDER BY v.id
                """).query(Long.class).list();
        if (variantIds.size() < 10 || adminId == null) {
            return;
        }
        // 5 orders, one per stage of the lifecycle — newest first on the dashboard
        String completed = order(userId, addressId, variantIds.get(0), variantIds.get(9));
        String shipped = order(userId, addressId, variantIds.get(2));
        String processing = order(userId, addressId, variantIds.get(4), variantIds.get(7));
        String review = order(userId, addressId, variantIds.get(6));
        order(userId, addressId, variantIds.get(8));

        for (String no : List.of(completed, shipped, processing, review)) {
            payments.submitProof(userId, no, demoSlip(), null, Instant.now());
        }
        for (String no : List.of(completed, shipped, processing)) {
            payments.verify(adminId, no, null);
            fulfillment.startProcessing(adminId, no, null);
        }
        fulfillment.ship(adminId, completed, null, Carrier.THAILAND_POST, "EF582614377TH", LocalDate.now().minusDays(4));
        fulfillment.complete(adminId, completed, null);
        fulfillment.ship(adminId, shipped, null, Carrier.FLASH, "TH0147258369A", LocalDate.now());
    }

    private String order(Long userId, Long addressId, Long... variantIds) {
        for (Long v : variantIds) {
            carts.addItem(CartRef.user(userId), v, 1);
        }
        return checkout.placeOrder(userId, addressId, UUID.randomUUID());
    }

    private MultipartFile demoSlip() {
        try {
            BufferedImage img = new BufferedImage(360, 560, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setColor(new Color(0x14, 0x8F, 0x4F));
            g.fillRect(0, 0, 360, 560);
            g.setColor(Color.WHITE);
            g.fillRoundRect(20, 80, 320, 420, 24, 24);
            g.setColor(new Color(0x11, 0x11, 0x11));
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
            g.drawString("DEMO TRANSFER SLIP", 52, 140);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 16));
            g.drawString("Successful transfer", 52, 190);
            g.drawString("To: SLAB SKATE SUPPLY", 52, 230);
            g.drawString("Ref: " + UUID.randomUUID().toString().substring(0, 13), 52, 270);
            g.dispose();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "png", out);
            return new BytesMultipartFile("slip.png", "image/png", out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Minimal MultipartFile so the seeder can use the real upload path. */
    private record BytesMultipartFile(String name, String type, byte[] bytes) implements MultipartFile {
        @Override public String getName() { return "slip"; }
        @Override public String getOriginalFilename() { return name; }
        @Override public String getContentType() { return type; }
        @Override public boolean isEmpty() { return bytes.length == 0; }
        @Override public long getSize() { return bytes.length; }
        @Override public byte[] getBytes() { return bytes; }
        @Override public InputStream getInputStream() { return new ByteArrayInputStream(bytes); }
        @Override public void transferTo(File dest) throws IOException { java.nio.file.Files.write(dest.toPath(), bytes); }
    }
}
