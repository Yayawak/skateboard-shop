package com.skateshop.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.skateshop.catalog.application.CatalogQueryService;
import com.skateshop.catalog.application.ProductAdminService;
import com.skateshop.catalog.application.ProductFilter;
import com.skateshop.common.error.NotFoundException;
import com.skateshop.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CatalogIntegrationTest extends IntegrationTest {

    @Autowired CatalogQueryService catalog;
    @Autowired ProductAdminService products;

    private long productIdOf(long variantId) {
        return jdbc.sql("SELECT product_id FROM product_variants WHERE id = :v").param("v", variantId)
                .query(Long.class).single();
    }

    @Test
    @DisplayName("FR-CAT-08 สินค้าปิดขายไม่แสดงหน้าร้าน (PLP/PDP) แต่ยังอยู่ในระบบ")
    void inactiveProductsAreHidden() {
        long visible = fx.variant(3, 500);
        long hidden = fx.variant(3, 700);
        long hiddenProduct = productIdOf(hidden);
        var form = products.getForm(hiddenProduct);
        form.setActive(false);
        products.update(hiddenProduct, form);

        var page = catalog.search(ProductFilter.all());
        assertThat(page.items()).extracting(p -> p.id()).containsExactly(productIdOf(visible));
        assertThatThrownBy(() -> catalog.productDetail(form.getSlug())).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("FR-CAT-03 กรองราคา + มีของเท่านั้น + เรียงราคา")
    void filtersAndSorting() {
        fx.variant(3, 500);
        fx.variant(0, 900);   // sold out
        fx.variant(2, 1500);
        var inStock = catalog.search(new ProductFilter(null, null, false, false, null, null, null, null, null, true,
                false, ProductFilter.Sort.PRICE_DESC, 0, 24));
        assertThat(inStock.items()).extracting(p -> p.minPrice().amount().intValue()).containsExactly(1500, 500);
        var cheap = catalog.search(new ProductFilter(null, null, false, false, null, null, null, null,
                new java.math.BigDecimal("1000"), false, false, ProductFilter.Sort.PRICE_ASC, 0, 24));
        assertThat(cheap.items()).extracting(p -> p.minPrice().amount().intValue()).containsExactly(500, 900);
    }

    @Test
    @DisplayName("FR-CAT-04 ค้นหาด้วยชื่อ/SKU")
    void search() {
        fx.variant(3, 500);
        assertThat(catalog.search(ProductFilter.all().withSize(24)).total()).isEqualTo(1);
        var bySku = catalog.search(new ProductFilter(null, null, false, false, "TST-", null, null, null, null,
                false, false, null, 0, 24));
        assertThat(bySku.total()).isEqualTo(1);
        var none = catalog.search(new ProductFilter(null, null, false, false, "zzzz", null, null, null, null,
                false, false, null, 0, 24));
        assertThat(none.total()).isZero();
    }
}
