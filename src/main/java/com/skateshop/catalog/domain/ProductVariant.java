package com.skateshop.catalog.domain;

import com.skateshop.common.money.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A sellable SKU, e.g. "Baker Brand Logo Deck — 8.25"". Stock columns are read-only here: only InventoryService
 * changes them with atomic SQL (ADR-003). Variants are never deleted once created, only deactivated (BR-08).
 */
@Entity
@Table(name = "product_variants")
public class ProductVariant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(nullable = false, unique = true)
    private String sku;

    @Column(name = "option_value")
    private String optionValue;

    @Column(nullable = false)
    private Money price;

    @Column(name = "compare_at_price")
    private Money compareAtPrice;

    @Column(name = "cost_price")
    private Money costPrice;

    @Column(name = "stock_on_hand", insertable = false, updatable = false)
    private int stockOnHand;

    @Column(name = "stock_reserved", insertable = false, updatable = false)
    private int stockReserved;

    @Column(name = "low_stock_threshold", nullable = false)
    private int lowStockThreshold = 2;

    @Column(name = "weight_g")
    private Integer weightGrams;

    @Column(name = "length_mm")
    private Integer lengthMm;

    @Column(name = "width_mm")
    private Integer widthMm;

    @Column(name = "height_mm")
    private Integer heightMm;

    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected ProductVariant() {}

    ProductVariant(Product product, String sku, String optionValue, int sortOrder) {
        this.product = product;
        this.sku = sku.trim().toUpperCase();
        this.optionValue = blankToNull(optionValue);
        this.sortOrder = sortOrder;
    }

    public void update(String sku, String optionValue, Money price, Money compareAtPrice, int lowStockThreshold,
                       Integer weightGrams, Integer lengthMm, Integer widthMm, Integer heightMm, boolean active) {
        if (price == null || !price.isPositive()) {
            throw new IllegalArgumentException("price must be positive");
        }
        this.sku = sku.trim().toUpperCase();
        this.optionValue = blankToNull(optionValue);
        this.price = price;
        this.compareAtPrice = compareAtPrice != null && compareAtPrice.isGreaterThan(price) ? compareAtPrice : null;
        this.lowStockThreshold = Math.max(0, lowStockThreshold);
        this.weightGrams = weightGrams;
        this.lengthMm = lengthMm;
        this.widthMm = widthMm;
        this.heightMm = heightMm;
        this.active = active;
    }

    public int available() {
        return stockOnHand - stockReserved;
    }

    public boolean isOnSale() {
        return compareAtPrice != null && compareAtPrice.isGreaterThan(price);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    public Long getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public String getSku() {
        return sku;
    }

    public String getOptionValue() {
        return optionValue;
    }

    public Money getPrice() {
        return price;
    }

    public Money getCompareAtPrice() {
        return compareAtPrice;
    }

    public Money getCostPrice() {
        return costPrice;
    }

    public int getStockOnHand() {
        return stockOnHand;
    }

    public int getStockReserved() {
        return stockReserved;
    }

    public int getLowStockThreshold() {
        return lowStockThreshold;
    }

    public Integer getWeightGrams() {
        return weightGrams;
    }

    public Integer getLengthMm() {
        return lengthMm;
    }

    public Integer getWidthMm() {
        return widthMm;
    }

    public Integer getHeightMm() {
        return heightMm;
    }

    public boolean isActive() {
        return active;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
