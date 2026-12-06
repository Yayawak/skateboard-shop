package com.skateshop.catalog.application;

import com.skateshop.catalog.domain.ShippingClass;
import com.skateshop.common.money.Money;

/**
 * Everything cart and ordering need to know about a variant right now — fresh price and availability. Ordering copies
 * these values into order_items as a snapshot (BR-03).
 */
public record VariantSnapshot(
        long variantId,
        long productId,
        String productSlug,
        String productName,
        String brandName,
        String sku,
        String optionName,
        String optionValue,
        Money price,
        Money compareAtPrice,
        int available,
        boolean sellable,
        ShippingClass shippingClass,
        String categorySlug,
        String parentCategorySlug,
        String imageKey) {

    /** "Width: 8.25"" or null. */
    public String optionLabel() {
        if (optionValue == null) {
            return null;
        }
        return optionName == null ? optionValue : optionName + ": " + optionValue;
    }

    public String displayName() {
        return optionValue == null ? productName : productName + " (" + optionValue + ")";
    }

    public String art() {
        return ProductArt.kind(categorySlug, parentCategorySlug);
    }

    public int hue() {
        return ProductArt.hue(productId);
    }
}
