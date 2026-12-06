package com.skateshop.ordering.domain;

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

/** Line with snapshot of what was bought and for how much (BR-03). */
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @Column(name = "variant_id", nullable = false)
    private long variantId;

    @Column(name = "product_slug_snapshot", nullable = false)
    private String productSlug;

    @Column(name = "product_name_snapshot", nullable = false)
    private String productName;

    @Column(name = "brand_snapshot", nullable = false)
    private String brand;

    @Column(name = "sku_snapshot", nullable = false)
    private String sku;

    @Column(name = "option_snapshot")
    private String option;

    @Column(name = "unit_price", nullable = false)
    private Money unitPrice;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "line_total", nullable = false)
    private Money lineTotal;

    protected OrderItem() {}

    public OrderItem(long variantId, String productSlug, String productName, String brand, String sku, String option,
                     Money unitPrice, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        this.variantId = variantId;
        this.productSlug = productSlug;
        this.productName = productName;
        this.brand = brand;
        this.sku = sku;
        this.option = option;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.lineTotal = unitPrice.times(quantity);
    }

    void attachTo(Order order) {
        this.order = order;
    }

    public Long getId() {
        return id;
    }

    public long getVariantId() {
        return variantId;
    }

    public String getProductSlug() {
        return productSlug;
    }

    public String getProductName() {
        return productName;
    }

    public String getBrand() {
        return brand;
    }

    public String getSku() {
        return sku;
    }

    public String getOption() {
        return option;
    }

    public Money getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public Money getLineTotal() {
        return lineTotal;
    }
}
