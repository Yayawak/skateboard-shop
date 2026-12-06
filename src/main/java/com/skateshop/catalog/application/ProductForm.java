package com.skateshop.catalog.application;

import com.skateshop.catalog.domain.ShippingClass;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Admin product editor (FR-ADM-02): product fields + inline variant rows. */
public class ProductForm {

    private Long id;
    private String slug;

    @NotBlank(message = "{validation.required}")
    @Size(max = 160)
    private String name;

    @NotNull(message = "{validation.required}")
    private Long categoryId;

    @NotNull(message = "{validation.required}")
    private Long brandId;

    private String description;
    private String optionName;
    private ShippingClass shippingClass = ShippingClass.STANDARD;
    private boolean featured;
    private boolean active = true;

    @Valid
    @NotEmpty(message = "{validation.variants}")
    private List<VariantForm> variants = new ArrayList<>(List.of(new VariantForm()));

    public static class VariantForm {
        private Long id;

        @NotBlank(message = "{validation.required}")
        @Pattern(regexp = "^[A-Za-z0-9._-]{3,60}$", message = "{validation.sku}")
        private String sku;

        private String optionValue;

        @NotNull(message = "{validation.required}")
        @DecimalMin(value = "1", message = "{validation.price}")
        private BigDecimal price;

        private BigDecimal compareAtPrice;
        private int lowStockThreshold = 2;
        private Integer weightGrams;
        private Integer lengthMm;
        private Integer widthMm;
        private Integer heightMm;
        private boolean active = true;

        // read-only display
        private int stockOnHand;
        private int stockReserved;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getSku() {
            return sku;
        }

        public void setSku(String sku) {
            this.sku = sku;
        }

        public String getOptionValue() {
            return optionValue;
        }

        public void setOptionValue(String optionValue) {
            this.optionValue = optionValue;
        }

        public BigDecimal getPrice() {
            return price;
        }

        public void setPrice(BigDecimal price) {
            this.price = price;
        }

        public BigDecimal getCompareAtPrice() {
            return compareAtPrice;
        }

        public void setCompareAtPrice(BigDecimal compareAtPrice) {
            this.compareAtPrice = compareAtPrice;
        }

        public int getLowStockThreshold() {
            return lowStockThreshold;
        }

        public void setLowStockThreshold(int lowStockThreshold) {
            this.lowStockThreshold = lowStockThreshold;
        }

        public Integer getWeightGrams() {
            return weightGrams;
        }

        public void setWeightGrams(Integer weightGrams) {
            this.weightGrams = weightGrams;
        }

        public Integer getLengthMm() {
            return lengthMm;
        }

        public void setLengthMm(Integer lengthMm) {
            this.lengthMm = lengthMm;
        }

        public Integer getWidthMm() {
            return widthMm;
        }

        public void setWidthMm(Integer widthMm) {
            this.widthMm = widthMm;
        }

        public Integer getHeightMm() {
            return heightMm;
        }

        public void setHeightMm(Integer heightMm) {
            this.heightMm = heightMm;
        }

        public boolean isActive() {
            return active;
        }

        public void setActive(boolean active) {
            this.active = active;
        }

        public int getStockOnHand() {
            return stockOnHand;
        }

        public void setStockOnHand(int stockOnHand) {
            this.stockOnHand = stockOnHand;
        }

        public int getStockReserved() {
            return stockReserved;
        }

        public void setStockReserved(int stockReserved) {
            this.stockReserved = stockReserved;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSlug() {
        return slug;
    }

    public void setSlug(String slug) {
        this.slug = slug;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public Long getBrandId() {
        return brandId;
    }

    public void setBrandId(Long brandId) {
        this.brandId = brandId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getOptionName() {
        return optionName;
    }

    public void setOptionName(String optionName) {
        this.optionName = optionName;
    }

    public ShippingClass getShippingClass() {
        return shippingClass;
    }

    public void setShippingClass(ShippingClass shippingClass) {
        this.shippingClass = shippingClass;
    }

    public boolean isFeatured() {
        return featured;
    }

    public void setFeatured(boolean featured) {
        this.featured = featured;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public List<VariantForm> getVariants() {
        return variants;
    }

    public void setVariants(List<VariantForm> variants) {
        this.variants = variants;
    }
}
