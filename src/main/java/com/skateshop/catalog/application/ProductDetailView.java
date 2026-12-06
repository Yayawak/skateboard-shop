package com.skateshop.catalog.application;

import com.skateshop.common.money.Money;
import java.util.List;

/** PDP model (FR-CAT-05). */
public record ProductDetailView(
        long id,
        String slug,
        String name,
        String description,
        String brandName,
        String brandSlug,
        String categoryName,
        String categorySlug,
        String parentCategoryName,
        String parentCategorySlug,
        String optionName,
        boolean oversize,
        List<String> images,
        List<Variant> variants) {

    public record Variant(long id, String sku, String optionValue, Money price, Money compareAtPrice, int available) {

        public boolean onSale() {
            return compareAtPrice != null && compareAtPrice.isGreaterThan(price);
        }

        public boolean soldOut() {
            return available <= 0;
        }
    }

    public boolean hasOptions() {
        return optionName != null && variants.size() > 1;
    }

    /** Single variant products (bearings, wax) skip the size grid. */
    public Variant onlyVariant() {
        return variants.size() == 1 ? variants.getFirst() : null;
    }

    public Money minPrice() {
        return variants.stream().map(Variant::price).min(Money::compareTo).orElse(Money.ZERO);
    }

    public Money maxPrice() {
        return variants.stream().map(Variant::price).max(Money::compareTo).orElse(Money.ZERO);
    }

    public Money compareAtPrice() {
        return variants.stream().filter(Variant::onSale).map(Variant::compareAtPrice).max(Money::compareTo)
                .orElse(null);
    }

    public int totalAvailable() {
        return variants.stream().mapToInt(v -> Math.max(v.available(), 0)).sum();
    }

    public boolean soldOut() {
        return totalAvailable() == 0;
    }

    public String art() {
        return ProductArt.kind(categorySlug, parentCategorySlug);
    }

    public int hue() {
        return ProductArt.hue(id);
    }
}
