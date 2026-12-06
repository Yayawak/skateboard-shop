package com.skateshop.inventory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skateshop.common.error.DomainException;
import com.skateshop.inventory.application.InventoryService;
import com.skateshop.support.Fixtures.Stock;
import com.skateshop.support.IntegrationTest;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class InventoryIntegrationTest extends IntegrationTest {

    @Autowired InventoryService inventory;

    @Test
    @DisplayName("FR-INV-01/03 รับเข้า → on_hand เพิ่ม + movement RECEIVE + อัปเดตทุน")
    void receive_logsMovement() {
        long v = fx.variant(0, 1000);
        int after = inventory.receive(v, 7, new BigDecimal("550"), "ล็อตใหม่", null);
        assertThat(after).isEqualTo(7);
        assertThat(inventory.movements(v)).singleElement()
                .satisfies(m -> {
                    assertThat(m.type()).isEqualTo("RECEIVE");
                    assertThat(m.delta()).isEqualTo(7);
                    assertThat(m.onHandAfter()).isEqualTo(7);
                });
        assertThat(inventory.row(v).costPrice().amount()).isEqualByComparingTo("550");
    }

    @Test
    @DisplayName("FR-INV-02/04 ปรับสต็อกต่ำกว่าที่ลูกค้าจองไว้ไม่ได้ และต้องมีเหตุผล")
    void adjust_cannotGoBelowReserved() {
        long v = fx.variant(5, 1000);
        fx.order(fx.customer(), v, 4);
        assertThatThrownBy(() -> inventory.adjust(v, -2, "นับใหม่", null))
                .isInstanceOf(DomainException.class).hasMessage("error.stock.adjustBelowReserved");
        assertThatThrownBy(() -> inventory.adjust(v, -1, " ", null)).isInstanceOf(DomainException.class);
        assertThat(inventory.adjust(v, -1, "เด็คบิ่น", null)).isEqualTo(4);
        assertThat(fx.stock(v)).isEqualTo(new Stock(4, 4));
    }

    @Test
    @DisplayName("BR-01 ด่านสุดท้าย: DB CHECK constraint ไม่ยอมให้สต็อกติดลบ แม้มีโค้ดเขียนผิด")
    void databaseRejectsNegativeStock() {
        long v = fx.variant(1, 1000);
        assertThatThrownBy(() -> jdbc.sql("UPDATE product_variants SET stock_reserved = 5 WHERE id = :id")
                .param("id", v).update()).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.sql("UPDATE product_variants SET stock_on_hand = -1 WHERE id = :id")
                .param("id", v).update()).isInstanceOf(DataIntegrityViolationException.class);
    }
}
