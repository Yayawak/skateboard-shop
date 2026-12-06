package com.skateshop.ordering.application;

import com.skateshop.common.time.ThaiTime;
import com.skateshop.ordering.infra.OrderRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/** FR-ORD-05: "SK-261029-7KQ2M" — date in Bangkok + 5 unambiguous base32 chars (no 0/O/1/I/L). */
@Component
class OrderNumberGenerator {

    private static final String ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyMMdd");

    private final SecureRandom random = new SecureRandom();
    private final OrderRepository orders;
    private final Clock clock;

    OrderNumberGenerator(OrderRepository orders, Clock clock) {
        this.orders = orders;
        this.clock = clock;
    }

    String next() {
        String prefix = "SK-" + LocalDate.now(clock.withZone(ThaiTime.ZONE)).format(DATE) + "-";
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(prefix);
            for (int i = 0; i < 5; i++) {
                sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (!orders.existsByOrderNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique order number");
    }
}
