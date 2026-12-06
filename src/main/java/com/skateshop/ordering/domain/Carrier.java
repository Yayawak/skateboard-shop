package com.skateshop.ordering.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Thai carriers the shop books manually (FR-SHP-02/03). Tracking formats and URLs are best-effort — verify against
 * each carrier's current site before go-live and adjust here (one place).
 */
public enum Carrier {
    THAILAND_POST("ไปรษณีย์ไทย", "^[A-Z]{2}[0-9]{9}TH$", "https://track.thailandpost.co.th/?trackNumber=%s"),
    FLASH("Flash Express", "^TH[0-9A-Z]{10,14}$", "https://www.flashexpress.co.th/fle/tracking?se=%s"),
    KERRY("KEX (Kerry)", "^[A-Z0-9]{10,20}$", "https://th.kex-express.com/th/track/?track=%s"),
    JT("J&T Express", "^[0-9]{12,15}$", "https://www.jtexpress.co.th/service/track?billcode=%s"),
    OTHER("อื่น ๆ", "^[A-Z0-9-]{6,30}$", null);

    private final String displayName;
    private final Pattern pattern;
    private final String urlTemplate;

    Carrier(String displayName, String regex, String urlTemplate) {
        this.displayName = displayName;
        this.pattern = Pattern.compile(regex);
        this.urlTemplate = urlTemplate;
    }

    public static String normalize(String trackingNumber) {
        return trackingNumber == null ? "" : trackingNumber.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    public boolean isValid(String trackingNumber) {
        return pattern.matcher(normalize(trackingNumber)).matches();
    }

    public String trackingUrl(String trackingNumber) {
        return urlTemplate == null ? null : urlTemplate.formatted(normalize(trackingNumber));
    }

    public String getDisplayName() {
        return displayName;
    }

    /** Example shown under the input so admins know the expected format. */
    public String example() {
        return switch (this) {
            case THAILAND_POST -> "EF123456789TH";
            case FLASH -> "TH01234567890";
            case KERRY -> "KEX0123456789";
            case JT -> "820012345678";
            case OTHER -> "ABC-123456";
        };
    }
}
