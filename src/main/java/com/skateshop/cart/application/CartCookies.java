package com.skateshop.cart.application;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseCookie;

/** Guest bag cookie (ADR-004): HttpOnly, SameSite=Lax, 30 days. */
public final class CartCookies {

    public static final String NAME = "CART_ID";

    private CartCookies() {}

    public static Optional<UUID> read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        return Arrays.stream(cookies)
                .filter(c -> NAME.equals(c.getName()))
                .findFirst()
                .flatMap(c -> {
                    try {
                        return Optional.of(UUID.fromString(c.getValue()));
                    } catch (IllegalArgumentException e) {
                        return Optional.empty();
                    }
                });
    }

    public static void write(HttpServletResponse response, UUID token, boolean secure) {
        response.addHeader("Set-Cookie", ResponseCookie.from(NAME, token.toString())
                .httpOnly(true).secure(secure).sameSite("Lax").path("/").maxAge(Duration.ofDays(30))
                .build().toString());
    }

    public static void clear(HttpServletResponse response) {
        response.addHeader("Set-Cookie", ResponseCookie.from(NAME, "")
                .httpOnly(true).sameSite("Lax").path("/").maxAge(0).build().toString());
    }

    /** Resolve the bag owner for this request. */
    public static CartRef resolve(Long userId, HttpServletRequest request) {
        return userId != null ? CartRef.user(userId) : CartRef.guest(read(request).orElse(null));
    }
}
