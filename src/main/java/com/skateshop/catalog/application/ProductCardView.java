package com.skateshop.catalog.application;

import com.skateshop.common.money.Money;
import java.time.Instant;
import java.util.List;

/** One tile on a product grid (fragments/product-card.html). Built in a single SQL query, no entities. */
public record ProductCardView(
        long id,
        String slug,
        String name,
        String brandName,
        String brandSlug,
        String categorySlug,
        String parentCategorySlug,
        String optionName,
        boolean featured,
        Instant createdAt,
        Money minPrice,
        Money maxPrice,
        Money compareAtPrice,
        int available,
        List<String> optionsInStock,
        String image1,
        String image2,
        boolean isNew) {

    public boolean onSale() {
        return compareAtPrice != null && compareAtPrice.isGreaterThan(minPrice);
    }

    public int percentOff() {
        return minPrice.percentOff(compareAtPrice);
    }

    public boolean soldOut() {
        return available <= 0;
    }

    public boolean lowStock() {
        return available > 0 && available <= 2;
    }

    public boolean hasPriceRange() {
        return maxPrice != null && maxPrice.isGreaterThan(minPrice);
    }

    public String art() {
        return ProductArt.kind(categorySlug, parentCategorySlug);
    }

    public int hue() {
        return ProductArt.hue(id);
    }
}
