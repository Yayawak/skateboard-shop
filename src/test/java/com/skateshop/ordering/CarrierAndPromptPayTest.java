package com.skateshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;

import com.skateshop.common.money.Money;
import com.skateshop.ordering.application.PromptPayQr;
import com.skateshop.ordering.domain.Carrier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class CarrierAndPromptPayTest {

    @ParameterizedTest
    @EnumSource(Carrier.class)
    @DisplayName("ตัวอย่างเลขพัสดุของแต่ละขนส่งผ่านการตรวจรูปแบบของตัวเอง")
    void examplesAreValid(Carrier carrier) {
        assertThat(carrier.isValid(carrier.example())).isTrue();
    }

    @Test
    @DisplayName("T-08 (unit) เลขไปรษณีย์ไทยผิดรูปแบบ → invalid; ช่องว่าง/ตัวเล็กถูก normalize")
    void thailandPostFormat() {
        assertThat(Carrier.THAILAND_POST.isValid("12345")).isFalse();
        assertThat(Carrier.THAILAND_POST.isValid("EF12345678TH")).isFalse();
        assertThat(Carrier.THAILAND_POST.isValid("ef 123456789 th")).isTrue();
        assertThat(Carrier.THAILAND_POST.trackingUrl("ef123456789th")).endsWith("EF123456789TH");
        assertThat(Carrier.OTHER.trackingUrl("ABC-123456")).isNull();
    }

    @Test
    @DisplayName("PromptPay payload: EMVCo tags + ยอดเงิน + CRC16 ถูกต้อง")
    void promptPayPayload() {
        String payload = PromptPayQr.payload("081-234-5678", Money.of("3840"));
        assertThat(payload).startsWith("000201010212");
        assertThat(payload).contains("0016A000000677010111").contains("01130066812345678");
        assertThat(payload).contains("5802TH").contains("5303764").contains("54073840.00");
        String body = payload.substring(0, payload.length() - 4);
        assertThat(payload.substring(payload.length() - 4)).isEqualTo(crc(body));
    }

    @Test
    @DisplayName("PromptPay ด้วยเลขบัตร/เลขผู้เสียภาษี 13 หลัก → tag 02")
    void promptPayNationalId() {
        assertThat(PromptPayQr.payload("1234567890123", null)).contains("02131234567890123").startsWith("000201010211");
    }

    private static String crc(String s) { // independent CRC-16/CCITT-FALSE implementation
        int crc = 0xFFFF;
        for (char ch : s.toCharArray()) {
            for (int i = 0; i < 8; i++) {
                boolean bit = ((ch >> (7 - i) & 1) == 1);
                boolean c15 = ((crc >> 15 & 1) == 1);
                crc <<= 1;
                if (c15 ^ bit) {
                    crc ^= 0x1021;
                }
            }
        }
        return String.format("%04X", crc & 0xFFFF);
    }
}
