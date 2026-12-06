package com.skateshop.common.time;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.chrono.ThaiBuddhistChronology;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Display helper used from templates as {@code @thaiTime}. Data is stored in UTC; we show Asia/Bangkok, B.E. year. */
@Component("thaiTime")
public class ThaiTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Bangkok");
    private static final Locale TH = Locale.of("th", "TH");

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", TH)
            .withChronology(ThaiBuddhistChronology.INSTANCE)
            .withZone(ZONE);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", TH)
            .withChronology(ThaiBuddhistChronology.INSTANCE);

    public String format(Instant instant) {
        return instant == null ? "" : DATE_TIME.format(instant);
    }

    public String date(LocalDate date) {
        return date == null ? "" : DATE.format(date);
    }

    public String date(Instant instant) {
        return instant == null ? "" : DATE.format(instant.atZone(ZONE).toLocalDate());
    }

    /** Value for {@code <input type="datetime-local">}. */
    public String inputValue(Instant instant) {
        return instant == null ? "" : instant.atZone(ZONE).toLocalDateTime().withSecond(0).withNano(0).toString();
    }

    /** "5 ชม. 12 นาที" until the given instant; empty if already past. */
    public String remaining(Instant until) {
        if (until == null) {
            return "";
        }
        Duration d = Duration.between(Instant.now(), until);
        if (d.isNegative()) {
            return "";
        }
        long h = d.toHours();
        long m = d.toMinutesPart();
        return h > 0 ? h + " ชม. " + m + " นาที" : m + " นาที";
    }

    /** "10 นาทีที่แล้ว" style relative time for admin lists. */
    public String ago(Instant instant) {
        if (instant == null) {
            return "";
        }
        Duration d = Duration.between(instant, Instant.now());
        if (d.toMinutes() < 1) {
            return "เมื่อสักครู่";
        }
        if (d.toHours() < 1) {
            return d.toMinutes() + " นาทีที่แล้ว";
        }
        if (d.toDays() < 1) {
            return d.toHours() + " ชม. ที่แล้ว";
        }
        return d.toDays() + " วันที่แล้ว";
    }
}
