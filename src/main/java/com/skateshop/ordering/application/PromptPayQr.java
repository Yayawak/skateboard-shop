package com.skateshop.ordering.application;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.skateshop.common.config.ShopProperties;
import com.skateshop.common.money.Money;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Thai QR / PromptPay payload (EMVCo merchant-presented, tag 29) with the order amount embedded, rendered as PNG.
 * Customers scan it in any Thai banking app (FR-PAY-01).
 */
@Component
public class PromptPayQr {

    private final String promptPayId;

    public PromptPayQr(ShopProperties props) {
        this.promptPayId = props.bank().promptPayId();
    }

    public byte[] png(Money amount, int size) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(payload(promptPayId, amount), BarcodeFormat.QR_CODE, size,
                    size, Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 1));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException e) {
            throw new IllegalStateException(e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Public for tests. Phone "0812345678" → "0066812345678"; 13-digit IDs are used as-is (tag 02). */
    public static String payload(String id, Money amount) {
        String digits = id.replaceAll("[^0-9]", "");
        String account = digits.length() >= 13
                ? field("02", digits)
                : field("01", ("0000000000000" + "66" + digits.replaceFirst("^0", "")).substring(
                        ("0000000000000" + "66" + digits.replaceFirst("^0", "")).length() - 13));
        String merchant = field("00", "A000000677010111") + account;
        StringBuilder sb = new StringBuilder()
                .append(field("00", "01"))
                .append(field("01", amount == null ? "11" : "12"))
                .append(field("29", merchant))
                .append(field("53", "764"))
                .append(field("58", "TH"));
        if (amount != null) {
            sb.append(field("54", amount.plain()));
        }
        sb.append("6304");
        return sb + crc16(sb.toString());
    }

    private static String field(String tag, String value) {
        return tag + "%02d".formatted(value.length()) + value;
    }

    /** CRC-16/CCITT-FALSE (poly 0x1021, init 0xFFFF), uppercase hex. */
    static String crc16(String data) {
        int crc = 0xFFFF;
        for (byte b : data.getBytes(StandardCharsets.US_ASCII)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return "%04X".formatted(crc);
    }
}
