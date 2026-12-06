package com.skateshop.support;

import com.skateshop.cart.application.CartRef;
import com.skateshop.cart.application.CartService;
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
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;

/** Builds test data through the real application services, so fixtures obey the same rules as production. */
@TestComponent
public class Fixtures {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};

    private final UserService users;
    private final AddressService addresses;
    private final TaxonomyAdminService taxonomy;
    private final ProductAdminService products;
    private final InventoryService inventory;
    private final CartService carts;
    private final CheckoutService checkout;
    private final JdbcClient jdbc;
    private final AtomicInteger seq = new AtomicInteger();
    private Long categoryId;
    private Long brandId;

    public Fixtures(UserService users, AddressService addresses, TaxonomyAdminService taxonomy,
                    ProductAdminService products, InventoryService inventory, CartService carts,
                    CheckoutService checkout, JdbcClient jdbc) {
        this.users = users;
        this.addresses = addresses;
        this.taxonomy = taxonomy;
        this.products = products;
        this.inventory = inventory;
        this.carts = carts;
        this.checkout = checkout;
        this.jdbc = jdbc;
    }

    void reset() {
        categoryId = null;
        brandId = null;
    }

    public record Customer(Long id, Long addressId, String email) {}

    public record Stock(int onHand, int reserved) {
        public int available() {
            return onHand - reserved;
        }
    }

    public Customer customer() {
        int n = seq.incrementAndGet();
        RegistrationForm f = new RegistrationForm();
        f.setFullName("Customer " + n);
        f.setEmail("c" + n + "-" + UUID.randomUUID().toString().substring(0, 6) + "@test.local");
        f.setPassword("password123");
        f.setAcceptTerms(true);
        Long id = users.register(f).id();
        AddressForm a = new AddressForm();
        a.setRecipientName("Customer " + n);
        a.setPhone("0812345678");
        a.setLine1("1 Test Road");
        a.setSubdistrict("Bang Na Nuea");
        a.setDistrict("Bang Na");
        a.setProvince("Bangkok");
        a.setPostalCode("10260");
        return new Customer(id, addresses.create(id, a).id(), f.getEmail());
    }

    public Long admin() {
        users.ensureAdmin("admin@test.local", "password123", "Admin");
        return jdbc.sql("SELECT id FROM users WHERE email = 'admin@test.local'").query(Long.class).single();
    }

    /** A sellable single-variant product with {@code stock} units on hand. */
    public long variant(int stock, int price) {
        return variant(stock, price, ShippingClass.STANDARD);
    }

    public long variant(int stock, int price, ShippingClass shippingClass) {
        ensureTaxonomy();
        int n = seq.incrementAndGet();
        ProductForm form = new ProductForm();
        form.setName("Test Product " + n);
        form.setCategoryId(categoryId);
        form.setBrandId(brandId);
        form.setShippingClass(shippingClass);
        ProductForm.VariantForm v = new ProductForm.VariantForm();
        v.setSku("TST-" + n);
        v.setPrice(BigDecimal.valueOf(price));
        form.setVariants(new java.util.ArrayList<>(List.of(v)));
        Long productId = products.create(form);
        long variantId = products.getForm(productId).getVariants().getFirst().getId();
        if (stock > 0) {
            inventory.receive(variantId, stock, BigDecimal.valueOf(price / 2), "fixture", null);
        }
        return variantId;
    }

    public void addToBag(Long userId, long variantId, int qty) {
        carts.addItem(CartRef.user(userId), variantId, qty);
    }

    public String order(Customer c, long variantId, int qty) {
        addToBag(c.id(), variantId, qty);
        return checkout.placeOrder(c.id(), c.addressId(), UUID.randomUUID());
    }

    public Stock stock(long variantId) {
        return jdbc.sql("SELECT stock_on_hand, stock_reserved FROM product_variants WHERE id = :id")
                .param("id", variantId)
                .query((rs, i) -> new Stock(rs.getInt(1), rs.getInt(2))).single();
    }

    public String status(String orderNumber) {
        return jdbc.sql("SELECT status FROM orders WHERE order_number = :n").param("n", orderNumber)
                .query(String.class).single();
    }

    public void setPrice(long variantId, int price) {
        jdbc.sql("UPDATE product_variants SET price = :p WHERE id = :id").param("p", price).param("id", variantId)
                .update();
    }

    public MockMultipartFile slip() {
        byte[] bytes = new byte[64];
        System.arraycopy(PNG, 0, bytes, 0, PNG.length);
        return new MockMultipartFile("slip", "slip.png", "image/png", bytes);
    }

    private void ensureTaxonomy() {
        if (categoryId == null) {
            categoryId = taxonomy.saveCategory(null, "Decks", "decks", null, 1);
            brandId = taxonomy.saveBrand(null, "Test Brand", false, null);
        }
    }
}
