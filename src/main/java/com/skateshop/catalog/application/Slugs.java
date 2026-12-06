package com.skateshop.catalog.application;

import java.text.Normalizer;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;

/** URL slugs: "Baker Brand Logo Deck 8.25"" → "baker-brand-logo-deck-8-25". */
public final class Slugs {

    private Slugs() {}

    public static String slugify(String input) {
        String s = Normalizer.normalize(input == null ? "" : input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (s.length() > 150) {
            s = s.substring(0, 150).replaceAll("-+$", "");
        }
        return s.isEmpty() ? "item-" + UUID.randomUUID().toString().substring(0, 8) : s;
    }

    /** Appends -2, -3… until {@code taken} says the slug is free. */
    public static String unique(String input, Predicate<String> taken) {
        String base = slugify(input);
        String candidate = base;
        for (int i = 2; taken.test(candidate); i++) {
            candidate = base + "-" + i;
        }
        return candidate;
    }
}
