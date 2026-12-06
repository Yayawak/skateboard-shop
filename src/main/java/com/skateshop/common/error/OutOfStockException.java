package com.skateshop.common.error;

/** Requested quantity exceeds available stock (on_hand − reserved). */
public class OutOfStockException extends BusinessException {

    private final long variantId;
    private final int available;

    public OutOfStockException(long variantId, int available) {
        this(variantId, available, "");
    }

    public OutOfStockException(long variantId, int available, String itemName) {
        super(available > 0 ? "error.stock.insufficient" : "error.stock.soldOut", itemName, available);
        this.variantId = variantId;
        this.available = Math.max(available, 0);
    }

    public long getVariantId() {
        return variantId;
    }

    public int getAvailable() {
        return available;
    }
}
