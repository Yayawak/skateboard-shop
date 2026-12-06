package com.skateshop.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.skateshop.common.money.Money;
import com.skateshop.inventory.domain.StockLine;
import com.skateshop.storage.application.FileTypeSniffer;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MoneyAndFilesTest {

    @Test
    @DisplayName("Money: scale 2 HALF_UP, แสดงผลแบบไทย, ส่วนลด %")
    void money() {
        assertThat(Money.of("10.005").amount()).isEqualByComparingTo("10.01");
        assertThat(Money.of(1290).display()).isEqualTo("฿1,290");
        assertThat(Money.of("1290.50").display()).isEqualTo("฿1,290.50");
        assertThat(Money.of(1990).times(3).plus(Money.of(120)).plain()).isEqualTo("6090.00");
        assertThat(Money.of(2190).percentOff(Money.of(2590))).isEqualTo(15);
        assertThat(Money.of(2190).percentOff(null)).isZero();
    }

    @Test
    @DisplayName("T-15 ตรวจชนิดไฟล์จาก magic bytes ไม่ใช่ชื่อไฟล์")
    void sniffing() {
        assertThat(FileTypeSniffer.detect(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})).contains("image/jpeg");
        assertThat(FileTypeSniffer.detect(new byte[] {(byte) 0x89, 'P', 'N', 'G'})).contains("image/png");
        assertThat(FileTypeSniffer.detect("%PDF-1.7".getBytes())).contains("application/pdf");
        assertThat(FileTypeSniffer.detect("RIFF\0\0\0\0WEBP".getBytes())).contains("image/webp");
        assertThat(FileTypeSniffer.detect(new byte[] {'M', 'Z', (byte) 0x90, 0})).isEmpty();
        assertThat(FileTypeSniffer.detect(new byte[] {1})).isEmpty();
    }

    @Test
    @DisplayName("StockLine.normalize: รวมรายการซ้ำและเรียงตาม variant id (กัน deadlock — ADR-003)")
    void stockLinesAreMergedAndSorted() {
        assertThat(StockLine.normalize(List.of(new StockLine(9, 1), new StockLine(3, 2), new StockLine(9, 4))))
                .containsExactly(new StockLine(3, 2), new StockLine(9, 5));
    }
}
