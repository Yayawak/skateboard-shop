package com.skateshop.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skateshop.cart.application.CartRef;
import com.skateshop.cart.application.CartService;
import com.skateshop.cart.application.CartView;
import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.OutOfStockException;
import com.skateshop.support.Fixtures.Customer;
import com.skateshop.support.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CartIntegrationTest extends IntegrationTest {

    @Autowired CartService carts;

    @Test
    @DisplayName("Guest ใส่ตะกร้าได้ — ได้ guest token ใหม่ (ADR-004)")
    void guestCanAddItems() {
        long v = fx.variant(5, 500);
        UUID token = carts.addItem(CartRef.guest(null), v, 2);
        assertThat(token).isNotNull();
        assertThat(carts.count(CartRef.guest(token))).isEqualTo(2);
    }

    @Test
    @DisplayName("ใส่เกินสต็อก → OutOfStock, เกิน 10 ชิ้น → DomainException (BR-09)")
    void addItem_respectsStockAndLineLimit() {
        Customer c = fx.customer();
        long scarce = fx.variant(2, 500);
        long plenty = fx.variant(50, 100);
        assertThatThrownBy(() -> fx.addToBag(c.id(), scarce, 3)).isInstanceOf(OutOfStockException.class);
        assertThatThrownBy(() -> fx.addToBag(c.id(), plenty, 11)).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("T-14 Login แล้ว merge ตะกร้า guest เกิน available → cap ที่ available และแจ้ง capped")
    void mergeGuestCart_capsToAvailable() {
        Customer c = fx.customer();
        long v = fx.variant(3, 500);
        fx.addToBag(c.id(), v, 2);
        UUID guest = carts.addItem(CartRef.guest(null), v, 2);

        boolean capped = carts.mergeGuestCart(guest, c.id());

        assertThat(capped).isTrue();
        assertThat(carts.count(CartRef.user(c.id()))).isEqualTo(3);
        assertThat(carts.count(CartRef.guest(guest))).isZero();
    }

    @Test
    @DisplayName("FR-CRT-03 ตะกร้าแจ้งปัญหาเมื่อสต็อกไม่พอหลังใส่ตะกร้า (ตะกร้าไม่จองสต็อก)")
    void cartFlagsInsufficientStock() {
        Customer c = fx.customer();
        long v = fx.variant(2, 500);
        fx.addToBag(c.id(), v, 2);
        fx.order(fx.customer(), v, 1); // someone else buys one — carts never reserve

        CartView view = carts.view(CartRef.user(c.id()));
        assertThat(view.hasIssues()).isTrue();
        assertThat(view.lines().getFirst().issue()).isEqualTo(CartView.Issue.INSUFFICIENT);
        assertThat(view.checkoutReady()).isFalse();
    }
}
