package com.skateshop.catalog.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.hibernate.annotations.BatchSize;

/** Shared product information. Price and stock live on {@link ProductVariant} (ADR-002). */
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "brand_id")
    private Brand brand;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String slug;

    private String description;

    @Column(name = "option_name")
    private String optionName;

    @Enumerated(EnumType.STRING)
    @Column(name = "shipping_class", nullable = false)
    private ShippingClass shippingClass = ShippingClass.STANDARD;

    private boolean featured;

    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL)
    @OrderBy("sortOrder ASC, id ASC")
    @BatchSize(size = 50)
    private List<ProductVariant> variants = new ArrayList<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC, id ASC")
    @BatchSize(size = 50)
    private List<ProductImage> images = new ArrayList<>();

    protected Product() {}

    public Product(Category category, Brand brand, String name, String slug, Instant now) {
        this.category = category;
        this.brand = brand;
        this.name = name.trim();
        this.slug = slug;
        this.createdAt = now;
    }

    public void update(Category category, Brand brand, String name, String description, String optionName,
                       ShippingClass shippingClass, boolean featured, boolean active) {
        this.category = category;
        this.brand = brand;
        this.name = name.trim();
        this.description = description;
        this.optionName = optionName == null || optionName.isBlank() ? null : optionName.trim();
        this.shippingClass = shippingClass;
        this.featured = featured;
        this.active = active;
    }

    public ProductVariant addVariant(String sku, String optionValue) {
        ProductVariant variant = new ProductVariant(this, sku, optionValue, variants.size());
        variants.add(variant);
        return variant;
    }

    public ProductImage addImage(String storageKey, String altText) {
        ProductImage image = new ProductImage(this, storageKey, altText, images.size());
        images.add(image);
        return image;
    }

    public void removeImage(Long imageId) {
        images.removeIf(i -> i.getId().equals(imageId));
        renumberImages();
    }

    /** Moves an image one step towards the front (it becomes the cover when it reaches index 0). */
    public void moveImageUp(Long imageId) {
        for (int i = 1; i < images.size(); i++) {
            if (images.get(i).getId().equals(imageId)) {
                Collections.swap(images, i, i - 1);
                break;
            }
        }
        renumberImages();
    }

    private void renumberImages() {
        for (int i = 0; i < images.size(); i++) {
            images.get(i).setSortOrder(i);
        }
    }

    public Long getId() {
        return id;
    }

    public Category getCategory() {
        return category;
    }

    public Brand getBrand() {
        return brand;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getDescription() {
        return description;
    }

    public String getOptionName() {
        return optionName;
    }

    public ShippingClass getShippingClass() {
        return shippingClass;
    }

    public boolean isFeatured() {
        return featured;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public long getVersion() {
        return version;
    }

    public List<ProductVariant> getVariants() {
        return Collections.unmodifiableList(variants);
    }

    public List<ProductImage> getImages() {
        return Collections.unmodifiableList(images);
    }
}
