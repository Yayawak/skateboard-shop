package com.skateshop.catalog.application;

import com.skateshop.catalog.domain.Brand;
import com.skateshop.catalog.domain.Category;
import com.skateshop.catalog.domain.Product;
import com.skateshop.catalog.domain.ProductImage;
import com.skateshop.catalog.domain.ProductVariant;
import com.skateshop.catalog.infra.BrandRepository;
import com.skateshop.catalog.infra.CategoryRepository;
import com.skateshop.catalog.infra.ProductRepository;
import com.skateshop.catalog.infra.ProductVariantRepository;
import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.NotFoundException;
import com.skateshop.common.money.Money;
import com.skateshop.storage.application.FileStorage;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** UC-20 Manage catalog. Variants are added or deactivated, never deleted (BR-08). */
@Service
public class ProductAdminService {

    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final FileStorage storage;
    private final JdbcClient jdbc;
    private final Clock clock;

    public ProductAdminService(ProductRepository products, ProductVariantRepository variants,
                               CategoryRepository categories, BrandRepository brands, FileStorage storage,
                               JdbcClient jdbc, Clock clock) {
        this.products = products;
        this.variants = variants;
        this.categories = categories;
        this.brands = brands;
        this.storage = storage;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResult<AdminProductRow> list(String q, int page, int size) {
        String like = q == null || q.isBlank() ? null : "%" + q.trim() + "%";
        String where = like == null ? "" : """
                 WHERE (p.name ILIKE :like OR b.name ILIKE :like
                        OR EXISTS (SELECT 1 FROM product_variants x WHERE x.product_id = p.id AND x.sku ILIKE :like))
                """;
        var countSql = jdbc.sql("SELECT count(*) FROM products p JOIN brands b ON b.id = p.brand_id" + where);
        if (like != null) {
            countSql = countSql.param("like", like);
        }
        long total = countSql.query(Long.class).single();
        var sql = jdbc.sql("""
                SELECT p.id, p.slug, p.name, b.name AS brand, c.name AS category, c.slug AS cat_slug,
                       pc.slug AS parent_slug, p.active, p.featured,
                       count(v.id) AS variant_count, MIN(v.price) AS min_price, MAX(v.price) AS max_price,
                       COALESCE(SUM(v.stock_on_hand), 0) AS on_hand, COALESCE(SUM(v.stock_reserved), 0) AS reserved,
                       bool_or(v.active AND v.stock_on_hand - v.stock_reserved <= v.low_stock_threshold) AS low_stock,
                       (SELECT i.storage_key FROM product_images i WHERE i.product_id = p.id
                         ORDER BY i.sort_order, i.id LIMIT 1) AS image
                FROM products p
                JOIN brands b ON b.id = p.brand_id
                JOIN categories c ON c.id = p.category_id
                LEFT JOIN categories pc ON pc.id = c.parent_id
                LEFT JOIN product_variants v ON v.product_id = p.id
                """ + where + """
                 GROUP BY p.id, b.id, c.id, pc.id
                 ORDER BY p.created_at DESC, p.id DESC
                 LIMIT :limit OFFSET :offset
                """)
                .param("limit", size)
                .param("offset", (long) page * size);
        if (like != null) {
            sql = sql.param("like", like);
        }
        List<AdminProductRow> rows = sql.query((rs, i) -> new AdminProductRow(
                rs.getLong("id"), rs.getString("slug"), rs.getString("name"), rs.getString("brand"),
                rs.getString("category"), rs.getInt("variant_count"), Money.of(rs.getBigDecimal("min_price")),
                Money.of(rs.getBigDecimal("max_price")), rs.getInt("on_hand"), rs.getInt("reserved"),
                rs.getBoolean("active"), rs.getBoolean("featured"), rs.getString("image"),
                rs.getString("cat_slug"), rs.getString("parent_slug"), rs.getBoolean("low_stock"))).list();
        return new PageResult<>(rows, page, size, total);
    }

    @Transactional(readOnly = true)
    public ProductForm getForm(Long productId) {
        Product p = load(productId);
        ProductForm f = new ProductForm();
        f.setId(p.getId());
        f.setSlug(p.getSlug());
        f.setName(p.getName());
        f.setCategoryId(p.getCategory().getId());
        f.setBrandId(p.getBrand().getId());
        f.setDescription(p.getDescription());
        f.setOptionName(p.getOptionName());
        f.setShippingClass(p.getShippingClass());
        f.setFeatured(p.isFeatured());
        f.setActive(p.isActive());
        f.setVariants(p.getVariants().stream().map(v -> {
            ProductForm.VariantForm vf = new ProductForm.VariantForm();
            vf.setId(v.getId());
            vf.setSku(v.getSku());
            vf.setOptionValue(v.getOptionValue());
            vf.setPrice(v.getPrice().amount());
            vf.setCompareAtPrice(v.getCompareAtPrice() == null ? null : v.getCompareAtPrice().amount());
            vf.setLowStockThreshold(v.getLowStockThreshold());
            vf.setWeightGrams(v.getWeightGrams());
            vf.setLengthMm(v.getLengthMm());
            vf.setWidthMm(v.getWidthMm());
            vf.setHeightMm(v.getHeightMm());
            vf.setActive(v.isActive());
            vf.setStockOnHand(v.getStockOnHand());
            vf.setStockReserved(v.getStockReserved());
            return vf;
        }).collect(Collectors.toCollection(java.util.ArrayList::new)));
        return f;
    }

    public record ImageView(Long id, String key, String alt) {}

    @Transactional(readOnly = true)
    public List<ImageView> images(Long productId) {
        return load(productId).getImages().stream()
                .map(i -> new ImageView(i.getId(), i.getStorageKey(), i.getAltText())).toList();
    }

    @Transactional
    public Long create(ProductForm form) {
        assertUniqueSkus(form, null);
        Category category = category(form.getCategoryId());
        Brand brand = brand(form.getBrandId());
        String slug = Slugs.unique(brand.getName() + " " + form.getName(), products::existsBySlug);
        Product product = new Product(category, brand, form.getName(), slug, Instant.now(clock));
        applyProduct(product, form, category, brand);
        for (ProductForm.VariantForm vf : form.getVariants()) {
            applyVariant(product.addVariant(vf.getSku(), vf.getOptionValue()), vf);
        }
        return products.save(product).getId();
    }

    @Transactional
    public void update(Long productId, ProductForm form) {
        Product product = load(productId);
        assertUniqueSkus(form, productId);
        Category category = category(form.getCategoryId());
        Brand brand = brand(form.getBrandId());
        applyProduct(product, form, category, brand);
        Map<Long, ProductVariant> existing = product.getVariants().stream()
                .collect(Collectors.toMap(ProductVariant::getId, Function.identity()));
        for (ProductForm.VariantForm vf : form.getVariants()) {
            ProductVariant variant = vf.getId() == null ? product.addVariant(vf.getSku(), vf.getOptionValue())
                    : existing.get(vf.getId());
            if (variant == null) {
                throw new NotFoundException("variant");
            }
            applyVariant(variant, vf);
        }
    }

    @Transactional
    public void addImages(Long productId, List<MultipartFile> files) {
        Product product = load(productId);
        for (MultipartFile file : files) {
            if (file != null && !file.isEmpty()) {
                product.addImage(storage.storePublic(file, "products").key(), product.getName());
            }
        }
    }

    /** Used by the dev seeder for already-stored keys. */
    @Transactional
    public void addImageKey(Long productId, String key) {
        Product product = load(productId);
        product.addImage(key, product.getName());
    }

    @Transactional
    public void removeImage(Long productId, Long imageId) {
        Product product = load(productId);
        product.getImages().stream().filter(i -> i.getId().equals(imageId)).findFirst()
                .map(ProductImage::getStorageKey)
                .ifPresent(key -> {
                    product.removeImage(imageId);
                    storage.delete(key);
                });
    }

    @Transactional
    public void moveImageUp(Long productId, Long imageId) {
        load(productId).moveImageUp(imageId);
    }

    private void applyProduct(Product product, ProductForm f, Category category, Brand brand) {
        product.update(category, brand, f.getName(), f.getDescription(), f.getOptionName(), f.getShippingClass(),
                f.isFeatured(), f.isActive());
    }

    private static void applyVariant(ProductVariant v, ProductForm.VariantForm f) {
        v.update(f.getSku(), f.getOptionValue(), Money.of(f.getPrice()), Money.of(f.getCompareAtPrice()),
                f.getLowStockThreshold(), f.getWeightGrams(), f.getLengthMm(), f.getWidthMm(), f.getHeightMm(),
                f.isActive());
    }

    private void assertUniqueSkus(ProductForm form, Long productId) {
        Set<String> seen = new HashSet<>();
        for (ProductForm.VariantForm vf : form.getVariants()) {
            String sku = vf.getSku().trim().toUpperCase();
            if (!seen.add(sku)) {
                throw new DomainException("error.sku.duplicate", sku);
            }
            boolean taken = vf.getId() == null ? variants.existsBySku(sku) : variants.existsBySkuAndIdNot(sku, vf.getId());
            if (taken) {
                throw new DomainException("error.sku.taken", sku);
            }
        }
    }

    private Product load(Long id) {
        return products.findByIdWithRefs(id).orElseThrow(() -> new NotFoundException("product"));
    }

    private Category category(Long id) {
        return categories.findById(id).orElseThrow(() -> new NotFoundException("category"));
    }

    private Brand brand(Long id) {
        return brands.findById(id).orElseThrow(() -> new NotFoundException("brand"));
    }
}
