package com.skateshop.inventory.application;

import com.skateshop.common.money.Money;

/** Admin inventory table row (one per variant). */
public record StockRow(long variantId, long productId, String productName, String brandName, String sku,
                       String optionValue, int onHand, int reserved, int threshold, Money costPrice, Money price,
                       boolean active) {

    public int available() {
        return onHand - reserved;
    }

    public boolean low() {
        return active && available() <= threshold;
    }

    public String label() {
        return optionValue == null ? productName : productName + " · " + optionValue;
    }
}
