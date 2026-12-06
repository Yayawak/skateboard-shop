package com.skateshop.cart.application;

import java.util.UUID;

/** Who owns the bag in this request: a logged-in user or a guest cookie (may be null for a brand-new visitor). */
public record CartRef(Long userId, UUID guestToken) {

    public static CartRef user(Long userId) {
        return new CartRef(userId, null);
    }

    public static CartRef guest(UUID token) {
        return new CartRef(null, token);
    }

    public boolean isUser() {
        return userId != null;
    }

    public boolean isEmptyGuest() {
        return userId == null && guestToken == null;
    }
}
