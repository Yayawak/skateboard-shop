package com.skateshop.catalog.application;

import java.util.List;

/** Filter sidebar values with product counts for the current page context. */
public record Facets(List<Value> brands, List<Value> options, String optionLabel, List<CategoryNode> subcategories) {

    public record Value(String value, String label, long count) {}

    public static Facets empty() {
        return new Facets(List.of(), List.of(), null, List.of());
    }
}
