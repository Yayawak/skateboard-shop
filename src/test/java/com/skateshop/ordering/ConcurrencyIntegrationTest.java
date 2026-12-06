package com.skateshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;

import com.skateshop.common.error.OutOfStockException;
import com.skateshop.ordering.application.CheckoutService;
import com.skateshop.ordering.application.PaymentService;
import com.skateshop.support.Fixtures.Customer;
import com.skateshop.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** NFR-01: never oversell, never double-commit — proven with real concurrent transactions on PostgreSQL. */
class ConcurrencyIntegrationTest extends IntegrationTest {

    @Autowired CheckoutService checkout;
    @Autowired PaymentService payments;

    @Test
    @DisplayName("T-03 50 คนแย่งซื้อพร้อมกัน สต็อก 5 → ขายได้ 5 พอดี, available = 0, ไม่ติดลบ")
    void concurrentCheckout_neverOversells() throws Exception {
        long variant = fx.variant(5, 1290);
        List<Customer> customers = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            Customer c = fx.customer();
            fx.addToBag(c.id(), variant, 1);
            customers.add(c);
        }
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
            for (Customer c : customers) {
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        checkout.placeOrder(c.id(), c.addressId(), UUID.randomUUID());
                        return true;
                    } catch (OutOfStockException e) {
                        return false;
                    }
                }));
            }
            start.countDown();
            long sold = 0;
            for (Future<Boolean> f : results) {
                if (f.get()) {
                    sold++;
                }
            }
            assertThat(sold).isEqualTo(5);
        }
        assertThat(fx.stock(variant).reserved()).isEqualTo(5);
        assertThat(fx.stock(variant).available()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM orders").query(Long.class).single()).isEqualTo(5);
    }

    @Test
    @DisplayName("T-04 แอดมิน 2 คนกดยืนยันสลิปพร้อมกัน → ตัดสต็อกครั้งเดียว")
    void concurrentVerify_commitsStockOnce() throws Exception {
        Long admin = fx.admin();
        Customer c = fx.customer();
        long variant = fx.variant(3, 990);
        String no = fx.order(c, variant, 2);
        payments.submitProof(c.id(), no, fx.slip(), null, null);

        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 4; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        payments.verify(admin, no, null);
                        return true;
                    } catch (RuntimeException e) {
                        return false;
                    }
                }));
            }
            start.countDown();
            long ok = 0;
            for (Future<Boolean> f : results) {
                if (f.get()) {
                    ok++;
                }
            }
            assertThat(ok).isEqualTo(1);
        }
        assertThat(fx.stock(variant)).isEqualTo(new com.skateshop.support.Fixtures.Stock(1, 0));
        assertThat(jdbc.sql("SELECT count(*) FROM inventory_movements WHERE type = 'SALE'").query(Long.class)
                .single()).isEqualTo(1);
        assertThat(fx.status(no)).isEqualTo("PAID");
    }
}
