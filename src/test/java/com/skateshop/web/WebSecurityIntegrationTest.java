package com.skateshop.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.skateshop.common.security.ShopUserPrincipal;
import com.skateshop.identity.application.UserService;
import com.skateshop.ordering.application.PaymentService;
import com.skateshop.support.Fixtures.Customer;
import com.skateshop.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

class WebSecurityIntegrationTest extends IntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired UserService users;
    @Autowired PaymentService payments;

    private ShopUserPrincipal principal(String email) {
        return (ShopUserPrincipal) users.loadUserByUsername(email);
    }

    @Test
    @DisplayName("หน้าร้านเปิดได้โดยไม่ login (home, PLP, PDP, bag, brands, pages)")
    void publicPages() throws Exception {
        long v = fx.variant(3, 990);
        String slug = jdbc.sql("SELECT p.slug FROM products p JOIN product_variants v ON v.product_id = p.id WHERE v.id = :v")
                .param("v", v).query(String.class).single();
        for (String path : new String[] {"/", "/c/decks", "/p/" + slug, "/bag", "/brands", "/sale", "/new",
                "/search?q=test", "/pages/faq", "/login", "/register"}) {
            mvc.perform(get(path)).andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("Guest เข้า /checkout → ไปหน้า login (FR-ORD-01)")
    void checkoutRequiresLogin() throws Exception {
        mvc.perform(get("/checkout")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/login*"));
    }

    @Test
    @DisplayName("T-09 ลูกค้า A เปิดออเดอร์/สลิป/QR ของ B → 404")
    void customerCannotSeeOthersOrders() throws Exception {
        Customer a = fx.customer();
        Customer b = fx.customer();
        String no = fx.order(b, fx.variant(3, 990), 1);
        payments.submitProof(b.id(), no, fx.slip(), null, null);
        Long paymentId = jdbc.sql("SELECT id FROM payments").query(Long.class).single();

        var asA = user(principal(a.email()));
        mvc.perform(get("/account/orders/" + no).with(asA)).andExpect(status().isNotFound());
        mvc.perform(get("/orders/" + no + "/pay").with(asA)).andExpect(status().isNotFound());
        mvc.perform(get("/orders/" + no + "/qr.png").with(asA)).andExpect(status().isNotFound());
        mvc.perform(get("/orders/" + no + "/payments/" + paymentId + "/proof").with(asA)).andExpect(status().isNotFound());

        var asB = user(principal(b.email()));
        mvc.perform(get("/account/orders/" + no).with(asB)).andExpect(status().isOk());
        mvc.perform(get("/orders/" + no + "/payments/" + paymentId + "/proof").with(asB))
                .andExpect(status().isOk()).andExpect(header().string("Content-Type", "image/png"));
    }

    @Test
    @DisplayName("T-16 ลูกค้าเข้า /admin → 403; แอดมินเข้าได้")
    void adminAreaIsForAdminsOnly() throws Exception {
        Customer c = fx.customer();
        fx.admin();
        mvc.perform(get("/admin").with(user(principal(c.email())))).andExpect(status().isForbidden());
        mvc.perform(get("/admin").with(user(principal("admin@test.local")))).andExpect(status().isOk());
        mvc.perform(get("/admin/orders").with(user(principal("admin@test.local")))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("T-17 POST โดยไม่มี CSRF token → 403")
    void postWithoutCsrfIsForbidden() throws Exception {
        long v = fx.variant(3, 990);
        mvc.perform(post("/bag/items").param("variantId", String.valueOf(v))).andExpect(status().isForbidden());
        mvc.perform(post("/bag/items").param("variantId", String.valueOf(v)).with(csrf()))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("HTMX Add to Bag (guest) → fragment drawer + badge OOB + cookie CART_ID")
    void htmxAddToBag() throws Exception {
        long v = fx.variant(3, 990);
        mvc.perform(post("/bag/items").param("variantId", String.valueOf(v)).header("HX-Request", "true").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("CART_ID"))
                .andExpect(content().string(containsString("hx-swap-oob")))
                .andExpect(content().string(containsString("เพิ่มลงตะกร้าแล้ว")));
    }

    @Test
    @DisplayName("HTMX error (สต็อกไม่พอ) → 422 + toast fragment retarget ไป #toasts")
    void htmxBusinessErrorBecomesToast() throws Exception {
        long v = fx.variant(1, 990);
        mvc.perform(post("/bag/items").param("variantId", String.valueOf(v)).param("qty", "2")
                        .header("HX-Request", "true").with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(header().string("HX-Retarget", "#toasts"))
                .andExpect(content().string(containsString("เหลือเพียง 1 ชิ้น")));
    }

    @Test
    @DisplayName("Login ด้วย redirect ภายนอก → ไม่ redirect ออกนอกเว็บ (open redirect guard)")
    void loginIgnoresExternalRedirect() throws Exception {
        Customer c = fx.customer();
        mvc.perform(post("/login").param("email", c.email()).param("password", "password123")
                        .param("redirect", "https://evil.example").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/"));
    }
}
