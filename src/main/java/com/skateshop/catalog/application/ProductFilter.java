package com.skateshop.catalog.application;

import java.math.BigDecimal;
import java.util.List;

/**
 * PLP query (FR-CAT-02/03/04). Context fields (category/brand/sale/new/q) define the page; refinement fields
 * (brands/options/price/inStock) come from the filter sidebar and are reflected in the URL.
 */
public record ProductFilter(
        Long categoryId,
        String contextBrandSlug,
        boolean onSale,
        boolean newArrivals,
        String q,
        List<String> brands,
        List<String> options,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        boolean inStockOnly,
        boolean featuredOnly,
        Sort sort,
        int page,
        int size) {

    public static final int DEFAULT_SIZE = 24;

    public enum Sort {
        FEATURED, NEWEST, PRICE_ASC, PRICE_DESC;

        public static Sort parse(String value) {
            if (value == null) {
                return FEATURED;
            }
            return switch (value) {
                case "newest" -> NEWEST;
                case "price_asc" -> PRICE_ASC;
                case "price_desc" -> PRICE_DESC;
                default -> FEATURED;
            };
        }

        public String param() {
            return switch (this) {
                case FEATURED -> "featured";
                case NEWEST -> "newest";
                case PRICE_ASC -> "price_asc";
                case PRICE_DESC -> "price_desc";
            };
        }
    }

    public ProductFilter {
        brands = brands == null ? List.of() : brands.stream().filter(s -> !s.isBlank()).toList();
        options = options == null ? List.of() : options.stream().filter(s -> !s.isBlank()).toList();
        q = q == null || q.isBlank() ? null : q.trim();
        sort = sort == null ? Sort.FEATURED : sort;
        page = Math.max(page, 0);
        size = size <= 0 ? DEFAULT_SIZE : Math.min(size, 60);
    }

    public static ProductFilter all() {
        return new ProductFilter(null, null, false, false, null, null, null, null, null, false, false,
                Sort.FEATURED, 0, DEFAULT_SIZE);
    }

    public ProductFilter withSize(int newSize) {
        return new ProductFilter(categoryId, contextBrandSlug, onSale, newArrivals, q, brands, options, minPrice,
                maxPrice, inStockOnly, featuredOnly, sort, page, newSize);
    }

    public ProductFilter withSort(Sort newSort) {
        return new ProductFilter(categoryId, contextBrandSlug, onSale, newArrivals, q, brands, options, minPrice,
                maxPrice, inStockOnly, featuredOnly, newSort, page, size);
    }

    public ProductFilter featured() {
        return new ProductFilter(categoryId, contextBrandSlug, onSale, newArrivals, q, brands, options, minPrice,
                maxPrice, true, true, sort, page, size);
    }

    public ProductFilter inCategory(Long id) {
        return new ProductFilter(id, contextBrandSlug, onSale, newArrivals, q, brands, options, minPrice,
                maxPrice, inStockOnly, featuredOnly, sort, page, size);
    }

    public ProductFilter withOptions(List<String> values) {
        return new ProductFilter(categoryId, contextBrandSlug, onSale, newArrivals, q, brands, values, minPrice,
                maxPrice, inStockOnly, featuredOnly, sort, page, size);
    }

    public boolean hasRefinements() {
        return !brands.isEmpty() || !options.isEmpty() || minPrice != null || maxPrice != null || inStockOnly;
    }
}
