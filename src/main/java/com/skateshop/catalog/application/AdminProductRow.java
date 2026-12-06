package com.skateshop.catalog.application;

import com.skateshop.common.money.Money;

public record AdminProductRow(long id, String slug, String name, String brandName, String categoryName,
                              int variantCount, Money minPrice, Money maxPrice, int onHand, int reserved,
                              boolean active, boolean featured, String imageKey, String categorySlug,
                              String parentCategorySlug, boolean lowStock) {

    public int available() {
        return onHand - reserved;
    }

    public String art() {
        return ProductArt.kind(categorySlug, parentCategorySlug);
    }

    public int hue() {
        return ProductArt.hue(id);
    }
}
