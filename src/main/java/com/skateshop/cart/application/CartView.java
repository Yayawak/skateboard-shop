package com.skateshop.cart.application;

import com.skateshop.catalog.application.VariantSnapshot;
import com.skateshop.common.money.Money;
import java.util.List;

/** Bag as shown to the customer, always priced from current catalog data (FR-CRT-03). */
public record CartView(List<Line> lines, Money subtotal, int itemCount, boolean hasIssues) {

    public enum Issue {
        NONE, UNAVAILABLE, SOLD_OUT, INSUFFICIENT
    }

    public record Line(Long itemId, VariantSnapshot variant, int quantity, Issue issue, int maxQuantity) {

        public Money lineTotal() {
            return variant.price().times(quantity);
        }

        public boolean ok() {
            return issue == Issue.NONE;
        }
    }

    public static CartView empty() {
        return new CartView(List.of(), Money.ZERO, 0, false);
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public boolean checkoutReady() {
        return !lines.isEmpty() && !hasIssues;
    }
}
