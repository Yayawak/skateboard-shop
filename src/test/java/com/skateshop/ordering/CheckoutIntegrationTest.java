package com.skateshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skateshop.cart.application.CartRef;
import com.skateshop.cart.application.CartService;
import com.skateshop.catalog.domain.ShippingClass;
import com.skateshop.common.error.OutOfStockException;
import com.skateshop.ordering.application.CheckoutService;
import com.skateshop.ordering.application.OrderQueryService;
import com.skateshop.support.Fixtures.Customer;
import com.skateshop.support.IntegrationTest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CheckoutIntegrationTest extends IntegrationTest {

    @Autowired CheckoutService checkout;
    @Autowired CartService carts;
    @Autowired OrderQueryService queries;

    @Test
    @DisplayName("T-01 สั่งสินค้าที่มีสต็อกพอ → PENDING_PAYMENT, จองสต็อก, snapshot ถูก, ตะกร้าว่าง")
    void placeOrder_reservesStockAndSnapshots() {
        Customer c = fx.customer();
        long deck = fx.variant(5, 2190, ShippingClass.OVERSIZE);
        long wax = fx.variant(10, 190);
        fx.addToBag(c.id(), deck, 1);
        fx.addToBag(c.id(), wax, 2);

        String no = checkout.placeOrder(c.id(), c.addressId(), UUID.randomUUID());

        var order = queries.getForCustomer(no, c.id());
        assertThat(order.status().name()).isEqualTo("PENDING_PAYMENT");
        assertThat(order.subtotal().amount()).isEqualByComparingTo("2570.00");
        assertThat(order.shippingFee().amount()).isEqualByComparingTo("0.00"); // ≥ ฿2,500 free shipping
        assertThat(order.total().amount()).isEqualByComparingTo("2570.00");
        assertThat(order.paymentDueAt()).isEqualTo(T0.plusSeconds(24 * 3600));
        assertThat(order.address().postalCode()).isEqualTo("10260");
        assertThat(order.items()).hasSize(2);
        assertThat(fx.stock(deck)).isEqualTo(new com.skateshop.support.Fixtures.Stock(5, 1));
        assertThat(fx.stock(wax)).isEqualTo(new com.skateshop.support.Fixtures.Stock(10, 2));
        assertThat(carts.count(CartRef.user(c.id()))).isZero();
        assertThat(order.history()).hasSize(1);
    }

    @Test
    @DisplayName("ค่าส่ง: ใช้คลาสที่แพงสุดในออเดอร์ (OVERSIZE ฿120) เมื่อยอดไม่ถึงเกณฑ์ส่งฟรี")
    void shippingFee_usesMostExpensiveClass() {
        Customer c = fx.customer();
        fx.addToBag(c.id(), fx.variant(3, 1690, ShippingClass.OVERSIZE), 1);
        fx.addToBag(c.id(), fx.variant(3, 190), 1);
        var order = queries.getForCustomer(checkout.placeOrder(c.id(), c.addressId(), UUID.randomUUID()), c.id());
        assertThat(order.shippingFee().amount()).isEqualByComparingTo(BigDecimal.valueOf(120));
        assertThat(order.total().amount()).isEqualByComparingTo("2000.00");
    }

    @Test
    @DisplayName("T-02 สั่งเกินสต็อก (1 ใน 3 รายการไม่พอ) → ปฏิเสธ ไม่มีรายการใดถูกจอง ไม่มีออเดอร์")
    void placeOrder_isAllOrNothing() {
        Customer c = fx.customer();
        long a = fx.variant(5, 500);
        long b = fx.variant(5, 500);
        long scarce = fx.variant(3, 500);
        fx.addToBag(c.id(), a, 1);
        fx.addToBag(c.id(), b, 1);
        fx.addToBag(c.id(), scarce, 3);
        // someone else buys 2 of the scarce item meanwhile
        fx.order(fx.customer(), scarce, 2);

        assertThatThrownBy(() -> checkout.placeOrder(c.id(), c.addressId(), UUID.randomUUID()))
                .isInstanceOf(OutOfStockException.class)
                .satisfies(e -> assertThat(((OutOfStockException) e).getAvailable()).isEqualTo(1));

        assertThat(fx.stock(a).reserved()).isZero();
        assertThat(fx.stock(b).reserved()).isZero();
        assertThat(fx.stock(scarce).reserved()).isEqualTo(2);
        assertThat(jdbc.sql("SELECT count(*) FROM orders WHERE user_id = :u").param("u", c.id())
                .query(Long.class).single()).isZero();
        assertThat(carts.count(CartRef.user(c.id()))).isEqualTo(5); // bag untouched
    }

    @Test
    @DisplayName("T-10 Submit checkout ซ้ำด้วย token เดิม → ได้ออเดอร์เดิม ไม่จองซ้ำ")
    void placeOrder_isIdempotentPerToken() {
        Customer c = fx.customer();
        long v = fx.variant(5, 900);
        fx.addToBag(c.id(), v, 2);
        UUID token = UUID.randomUUID();

        String first = checkout.placeOrder(c.id(), c.addressId(), token);
        fx.addToBag(c.id(), v, 1); // bag changes, user double-clicks the old form
        String second = checkout.placeOrder(c.id(), c.addressId(), token);

        assertThat(second).isEqualTo(first);
        assertThat(fx.stock(v).reserved()).isEqualTo(2);
        assertThat(jdbc.sql("SELECT count(*) FROM orders").query(Long.class).single()).isEqualTo(1);
    }

    @Test
    @DisplayName("T-12 ราคาสินค้าเปลี่ยนหลังสั่ง → order_items ยังเป็นราคาเดิม (BR-03)")
    void priceChangeAfterOrder_doesNotAffectOrder() {
        Customer c = fx.customer();
        long v = fx.variant(5, 1000);
        String no = fx.order(c, v, 1);
        fx.setPrice(v, 1500);
        var order = queries.getForCustomer(no, c.id());
        assertThat(order.items().getFirst().unitPrice().amount()).isEqualByComparingTo("1000.00");
        assertThat(order.subtotal().amount()).isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("ใช้ที่อยู่ของคนอื่นตอน checkout → 404 (ownership)")
    void placeOrder_withSomeoneElsesAddress_isNotFound() {
        Customer c = fx.customer();
        Customer other = fx.customer();
        fx.addToBag(c.id(), fx.variant(5, 500), 1);
        assertThatThrownBy(() -> checkout.placeOrder(c.id(), other.addressId(), UUID.randomUUID()))
                .isInstanceOf(com.skateshop.common.error.NotFoundException.class);
    }
}
