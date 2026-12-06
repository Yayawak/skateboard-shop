package com.skateshop.catalog.application;

/**
 * Chooses the placeholder illustration used when a product has no photo yet, so the storefront still looks finished
 * on day one. Rendered by templates/fragments/art.html.
 */
public final class ProductArt {

    private ProductArt() {}

    public static String kind(String categorySlug, String parentSlug) {
        String s = (categorySlug == null ? "" : categorySlug) + " " + (parentSlug == null ? "" : parentSlug);
        if (s.contains("wheel")) {
            return "wheel";
        }
        if (s.contains("truck")) {
            return "truck";
        }
        if (s.contains("bearing")) {
            return "bearing";
        }
        if (s.contains("shoe")) {
            return "shoe";
        }
        if (s.contains("deck") || s.contains("complete") || s.contains("cruiser") || s.contains("skateboard")) {
            return "deck";
        }
        if (s.contains("hat") || s.contains("cap") || s.contains("beanie")) {
            return "cap";
        }
        if (s.contains("apparel") || s.contains("tee") || s.contains("hood") || s.contains("shirt")
                || s.contains("pant") || s.contains("sock")) {
            return "tee";
        }
        return "sticker";
    }

    /** Stable hue per product so the grid looks varied but never changes between visits. */
    public static int hue(long id) {
        return (int) ((id * 47 + 17) % 360);
    }
}
