package com.skateshop.inventory.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** A quantity of one variant to reserve/commit/release. */
public record StockLine(long variantId, int quantity) {

    public StockLine {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
    }

    /**
     * Merges duplicates and sorts by variant id. Always touching rows in the same order prevents deadlocks between
     * concurrent checkouts that contain the same items (ADR-003).
     */
    public static List<StockLine> normalize(Collection<StockLine> lines) {
        Map<Long, Integer> merged = new TreeMap<>();
        for (StockLine line : lines) {
            merged.merge(line.variantId(), line.quantity(), Integer::sum);
        }
        List<StockLine> result = new ArrayList<>(merged.size());
        merged.forEach((id, qty) -> result.add(new StockLine(id, qty)));
        result.sort(Comparator.comparingLong(StockLine::variantId));
        return result;
    }
}
