package com.skateshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skateshop.common.error.BusinessException;
import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.IllegalStateTransitionException;
import com.skateshop.ordering.application.CustomerOrderService;
import com.skateshop.ordering.application.FulfillmentService;
import com.skateshop.ordering.application.OrderExpiryService;
import com.skateshop.ordering.application.OrderQueryService;
import com.skateshop.ordering.application.PaymentService;
import com.skateshop.ordering.domain.Carrier;
import com.skateshop.support.Fixtures.Customer;
import com.skateshop.support.Fixtures.Stock;
import com.skateshop.support.IntegrationTest;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class OrderLifecycleIntegrationTest extends IntegrationTest {

    @Autowired PaymentService payments;
    @Autowired FulfillmentService fulfillment;
    @Autowired CustomerOrderService customerOrders;
    @Autowired OrderExpiryService expiry;
    @Autowired OrderQueryService queries;

    Long admin;
    Customer c;
    long variant;

    @BeforeEach
    void setUp() {
        admin = fx.admin();
        c = fx.customer();
        variant = fx.variant(5, 1000);
    }

    @Test
    @DisplayName("T-18 Flow ครบ place → slip → verify → pack → ship → complete: สถานะ + history ครบ 6 แถว, สต็อกถูก")
    void fullHappyPath() {
        String no = fx.order(c, variant, 2);
        assertThat(fx.stock(variant)).isEqualTo(new Stock(5, 2));

        payments.submitProof(c.id(), no, fx.slip(), new BigDecimal("2050.00"), T0);
        assertThat(fx.status(no)).isEqualTo("PAYMENT_REVIEW");

        payments.verify(admin, no, null);
        assertThat(fx.status(no)).isEqualTo("PAID");
        assertThat(fx.stock(variant)).isEqualTo(new Stock(3, 0));

        fulfillment.startProcessing(admin, no, null);
        fulfillment.ship(admin, no, null, Carrier.THAILAND_POST, "ef 123456789 th", LocalDate.of(2026, 10, 30));
        var shipped = queries.getForCustomer(no, c.id());
        assertThat(shipped.status().name()).isEqualTo("SHIPPED");
        assertThat(shipped.shipment().trackingNumber()).isEqualTo("EF123456789TH");
        assertThat(shipped.shipment().trackingUrl()).contains("EF123456789TH");

        fulfillment.complete(admin, no, null);
        var done = queries.getForCustomer(no, c.id());
        assertThat(done.status().name()).isEqualTo("COMPLETED");
        assertThat(done.history()).extracting(h -> h.to().name())
                .containsExactly("PENDING_PAYMENT", "PAYMENT_REVIEW", "PAID", "PROCESSING", "SHIPPED", "COMPLETED");
        assertThat(done.shipment().status()).isEqualTo("DELIVERED");
        assertThat(fx.stock(variant)).isEqualTo(new Stock(3, 0));
    }

    @Test
    @DisplayName("T-04 กดยืนยันซ้ำ (ครั้งที่สอง) → error อ่านรู้เรื่อง ไม่ตัดสต็อกซ้ำ")
    void verifyTwice_secondFails() {
        String no = fx.order(c, variant, 1);
        payments.submitProof(c.id(), no, fx.slip(), null, null);
        payments.verify(admin, no, null);
        assertThatThrownBy(() -> payments.verify(admin, no, null)).isInstanceOf(BusinessException.class);
        assertThat(fx.stock(variant)).isEqualTo(new Stock(4, 0));
    }

    @Test
    @DisplayName("หน้าจอแอดมินเก่า (version ไม่ตรง) → ปฏิเสธ (ADR-009)")
    void staleVersion_isRejected() {
        String no = fx.order(c, variant, 1);
        long seenVersion = queries.getForAdmin(no).version();
        payments.submitProof(c.id(), no, fx.slip(), null, null); // order changed after admin loaded the page
        assertThatThrownBy(() -> payments.verify(admin, no, seenVersion))
                .isInstanceOf(DomainException.class).hasMessage("error.order.stale");
    }

    @Test
    @DisplayName("T-05 ลูกค้ายกเลิกตอน PENDING_PAYMENT → คืน reserved, on_hand เท่าเดิม")
    void customerCancel_releasesReservation() {
        String no = fx.order(c, variant, 3);
        customerOrders.cancel(c.id(), no);
        assertThat(fx.status(no)).isEqualTo("CANCELLED");
        assertThat(fx.stock(variant)).isEqualTo(new Stock(5, 0));
    }

    @Test
    @DisplayName("ลูกค้ายกเลิกหลังชำระเงินแล้วไม่ได้ (BR-07)")
    void customerCannotCancelAfterPaid() {
        String no = fx.order(c, variant, 1);
        payments.submitProof(c.id(), no, fx.slip(), null, null);
        payments.verify(admin, no, null);
        assertThatThrownBy(() -> customerOrders.cancel(c.id(), no)).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("T-06 แอดมินยกเลิกหลัง PAID → on_hand คืน + movement RETURN_TO_STOCK")
    void adminCancelAfterPaid_restocks() {
        String no = fx.order(c, variant, 2);
        payments.submitProof(c.id(), no, fx.slip(), null, null);
        payments.verify(admin, no, null);
        fulfillment.startProcessing(admin, no, null);
        assertThat(fx.stock(variant)).isEqualTo(new Stock(3, 0));

        fulfillment.cancel(admin, no, null, "ลูกค้าขอยกเลิก โอนเงินคืนแล้ว");

        assertThat(fx.status(no)).isEqualTo("CANCELLED");
        assertThat(fx.stock(variant)).isEqualTo(new Stock(5, 0));
        assertThat(jdbc.sql("SELECT count(*) FROM inventory_movements WHERE type = 'RETURN_TO_STOCK' AND reference = :n")
                .param("n", no).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    @DisplayName("T-07 ปฏิเสธสลิป → แนบใหม่ → ยืนยัน: payment เก่า REJECTED คงอยู่, ใหม่ VERIFIED, ต่อเวลา 24 ชม.")
    void rejectThenResubmit() {
        String no = fx.order(c, variant, 1);
        payments.submitProof(c.id(), no, fx.slip(), new BigDecimal("1"), null);
        clock.advance(Duration.ofHours(20));
        payments.reject(admin, no, null, "ยอดเงินไม่ตรงกับคำสั่งซื้อ");

        var afterReject = queries.getForCustomer(no, c.id());
        assertThat(afterReject.status().name()).isEqualTo("PENDING_PAYMENT");
        assertThat(afterReject.paymentDueAt()).isEqualTo(T0.plus(Duration.ofHours(44)));
        assertThat(afterReject.lastRejectReason()).isEqualTo("ยอดเงินไม่ตรงกับคำสั่งซื้อ");
        assertThat(fx.stock(variant).reserved()).isEqualTo(1); // still reserved

        payments.submitProof(c.id(), no, fx.slip(), new BigDecimal("1050"), null);
        payments.verify(admin, no, null);

        assertThat(jdbc.sql("SELECT status FROM payments ORDER BY id").query(String.class).list())
                .containsExactly("REJECTED", "VERIFIED");
        assertThat(fx.status(no)).isEqualTo("PAID");
    }

    @Test
    @DisplayName("T-08 บันทึก tracking ผิดรูปแบบ → error, ยัง PROCESSING, ไม่มี shipment")
    void invalidTracking_keepsProcessing() {
        String no = fx.order(c, variant, 1);
        payments.submitProof(c.id(), no, fx.slip(), null, null);
        payments.verify(admin, no, null);
        fulfillment.startProcessing(admin, no, null);

        assertThatThrownBy(() -> fulfillment.ship(admin, no, null, Carrier.THAILAND_POST, "12345", null))
                .isInstanceOf(DomainException.class);

        assertThat(fx.status(no)).isEqualTo("PROCESSING");
        assertThat(jdbc.sql("SELECT count(*) FROM shipments").query(Long.class).single()).isZero();
    }

    @Test
    @DisplayName("ส่งของก่อนชำระเงินไม่ได้ (state machine)")
    void cannotShipUnpaidOrder() {
        String no = fx.order(c, variant, 1);
        assertThatThrownBy(() -> fulfillment.ship(admin, no, null, Carrier.THAILAND_POST, "EF123456789TH", null))
                .isInstanceOf(IllegalStateTransitionException.class);
    }

    @Test
    @DisplayName("T-11 เลย 24 ชม. → EXPIRED + คืน reserved; ออเดอร์ PAYMENT_REVIEW ไม่ถูกแตะ")
    void expiry_releasesOnlyUnpaidOrders() {
        String unpaid = fx.order(c, variant, 2);
        String inReview = fx.order(fx.customer(), variant, 1);
        payments.submitProof(jdbc.sql("SELECT user_id FROM orders WHERE order_number = :n").param("n", inReview)
                .query(Long.class).single(), inReview, fx.slip(), null, null);

        clock.advance(Duration.ofHours(23));
        assertThat(expiry.expireOverdue()).isZero();

        clock.advance(Duration.ofHours(2));
        assertThat(expiry.expireOverdue()).isEqualTo(1);

        assertThat(fx.status(unpaid)).isEqualTo("EXPIRED");
        assertThat(fx.status(inReview)).isEqualTo("PAYMENT_REVIEW");
        assertThat(fx.stock(variant)).isEqualTo(new Stock(5, 1));
        assertThat(jdbc.sql("SELECT p.status FROM payments p JOIN orders o ON o.id = p.order_id WHERE o.order_number = :n")
                .param("n", unpaid).query(String.class).single()).isEqualTo("CANCELLED");
    }

    @Test
    @DisplayName("แนบสลิปหลังหมดเวลา → ปฏิเสธ (หมดเวลาชำระ)")
    void submitProofAfterWindow_isRejected() {
        String no = fx.order(c, variant, 1);
        clock.advance(Duration.ofHours(25));
        assertThatThrownBy(() -> payments.submitProof(c.id(), no, fx.slip(), null, null))
                .isInstanceOf(DomainException.class).hasMessage("error.payment.windowClosed");
    }

    @Test
    @DisplayName("T-15 ไฟล์ปลอม (.exe เปลี่ยนนามสกุลเป็น .png) → ปฏิเสธ, สถานะไม่เปลี่ยน")
    void fakeImage_isRejected() {
        String no = fx.order(c, variant, 1);
        var exe = new org.springframework.mock.web.MockMultipartFile("slip", "slip.png", "image/png",
                new byte[] {'M', 'Z', (byte) 0x90, 0, 3, 0, 0, 0, 4, 0, 0, 0});
        assertThatThrownBy(() -> payments.submitProof(c.id(), no, exe, null, null))
                .isInstanceOf(DomainException.class).hasMessage("error.file.invalidType");
        assertThat(fx.status(no)).isEqualTo("PENDING_PAYMENT");
    }
}
