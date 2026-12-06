package com.skateshop.catalog.infra;

import com.skateshop.catalog.application.Facets;
import com.skateshop.catalog.application.PageResult;
import com.skateshop.catalog.application.ProductCardView;
import com.skateshop.catalog.application.ProductFilter;
import com.skateshop.catalog.application.VariantSnapshot;
import com.skateshop.catalog.domain.ShippingClass;
import com.skateshop.common.money.Money;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Read-side SQL for the storefront. One query per grid page (no N+1): aggregates variants into price range,
 * availability and in-stock options. Filters are bound as named parameters — never concatenated user input.
 */
@Repository
public class ProductSearchRepository {

    private static final String CARD_SELECT = """
            SELECT p.id, p.slug, p.name, b.name AS brand_name, b.slug AS brand_slug,
                   c.slug AS cat_slug, pc.slug AS parent_slug, p.option_name, p.featured, p.created_at,
                   MIN(v.price) AS min_price, MAX(v.price) AS max_price,
                   MAX(v.compare_at_price) FILTER (WHERE v.compare_at_price > v.price) AS compare_at,
                   COALESCE(SUM(GREATEST(v.stock_on_hand - v.stock_reserved, 0)), 0) AS available,
                   string_agg(v.option_value, '|' ORDER BY v.sort_order, v.id)
                       FILTER (WHERE v.stock_on_hand - v.stock_reserved > 0 AND v.option_value IS NOT NULL) AS opts,
                   (SELECT i.storage_key FROM product_images i WHERE i.product_id = p.id
                     ORDER BY i.sort_order, i.id LIMIT 1) AS image1,
                   (SELECT i.storage_key FROM product_images i WHERE i.product_id = p.id
                     ORDER BY i.sort_order, i.id OFFSET 1 LIMIT 1) AS image2,
                   (p.created_at > now() - interval '30 days') AS is_new
            """;

    private static final String FROM = """
            FROM products p
            JOIN brands b ON b.id = p.brand_id
            JOIN categories c ON c.id = p.category_id
            LEFT JOIN categories pc ON pc.id = c.parent_id
            JOIN product_variants v ON v.product_id = p.id AND v.active
            """;

    private static final String GROUP_BY = " GROUP BY p.id, b.id, c.id, pc.id ";

    private final JdbcClient jdbc;

    public ProductSearchRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public PageResult<ProductCardView> search(ProductFilter f) {
        Map<String, Object> params = new HashMap<>();
        String where = where(f, params, true);
        String having = having(f, params);

        String base = FROM + where + GROUP_BY + having;
        long total = jdbc.sql("SELECT count(*) FROM (SELECT p.id " + base + ") t")
                .params(params).query(Long.class).single();

        params.put("limit", f.size());
        params.put("offset", (long) f.page() * f.size());
        List<ProductCardView> items = jdbc.sql(CARD_SELECT + base + orderBy(f) + " LIMIT :limit OFFSET :offset")
                .params(params)
                .query(ProductSearchRepository::mapCard)
                .list();
        return new PageResult<>(items, f.page(), f.size(), total);
    }

    /** Brand and option facets for the page context (ignores sidebar refinements so options don't vanish). */
    public Facets facets(ProductFilter f, String optionLabel) {
        Map<String, Object> params = new HashMap<>();
        String where = where(f, params, false);
        List<Facets.Value> brands = jdbc.sql("""
                        SELECT b.slug, b.name, count(DISTINCT p.id) AS n
                        """ + FROM + where + " GROUP BY b.slug, b.name ORDER BY b.name")
                .params(params)
                .query((rs, i) -> new Facets.Value(rs.getString(1), rs.getString(2), rs.getLong(3)))
                .list();
        List<Facets.Value> options = jdbc.sql("""
                        SELECT v.option_value, count(DISTINCT p.id) AS n
                        """ + FROM + where + """
                         AND v.option_value IS NOT NULL
                         AND v.stock_on_hand - v.stock_reserved > 0
                         GROUP BY v.option_value ORDER BY v.option_value
                        """)
                .params(params)
                .query((rs, i) -> new Facets.Value(rs.getString(1), rs.getString(1), rs.getLong(2)))
                .list();
        return new Facets(brands, options, optionLabel, List.of());
    }

    /** Distinct in-stock deck widths for the home page "Shop by width" strip. */
    public List<String> optionValuesInCategories(Collection<Long> categoryIds) {
        if (categoryIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                        SELECT DISTINCT v.option_value
                        FROM product_variants v JOIN products p ON p.id = v.product_id
                        WHERE p.active AND v.active AND p.category_id IN (:ids)
                          AND v.option_value IS NOT NULL AND v.stock_on_hand - v.stock_reserved > 0
                        ORDER BY v.option_value
                        """)
                .param("ids", categoryIds)
                .query(String.class)
                .list();
    }

    public Map<Long, Long> productCountsByBrand() {
        Map<Long, Long> counts = new HashMap<>();
        jdbc.sql("SELECT brand_id, count(*) FROM products WHERE active GROUP BY brand_id")
                .query(rs -> {
                    counts.put(rs.getLong(1), rs.getLong(2));
                });
        return counts;
    }

    /** Fresh variant data for cart/checkout (one round trip). */
    public List<VariantSnapshot> variantSnapshots(Collection<Long> variantIds) {
        if (variantIds.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                        SELECT v.id, p.id AS product_id, p.slug, p.name, b.name AS brand, v.sku, p.option_name,
                               v.option_value, v.price, v.compare_at_price,
                               v.stock_on_hand - v.stock_reserved AS available,
                               (p.active AND v.active) AS sellable, p.shipping_class, c.slug AS cat_slug,
                               pc.slug AS parent_slug,
                               (SELECT i.storage_key FROM product_images i WHERE i.product_id = p.id
                                 ORDER BY i.sort_order, i.id LIMIT 1) AS image
                        FROM product_variants v
                        JOIN products p ON p.id = v.product_id
                        JOIN brands b ON b.id = p.brand_id
                        JOIN categories c ON c.id = p.category_id
                        LEFT JOIN categories pc ON pc.id = c.parent_id
                        WHERE v.id IN (:ids)
                        """)
                .param("ids", variantIds)
                .query((rs, i) -> new VariantSnapshot(
                        rs.getLong("id"), rs.getLong("product_id"), rs.getString("slug"), rs.getString("name"),
                        rs.getString("brand"), rs.getString("sku"), rs.getString("option_name"),
                        rs.getString("option_value"), Money.of(rs.getBigDecimal("price")),
                        Money.of(rs.getBigDecimal("compare_at_price")), rs.getInt("available"),
                        rs.getBoolean("sellable"), ShippingClass.valueOf(rs.getString("shipping_class")),
                        rs.getString("cat_slug"), rs.getString("parent_slug"), rs.getString("image")))
                .list();
    }

    private static String where(ProductFilter f, Map<String, Object> params, boolean includeRefinements) {
        StringBuilder sql = new StringBuilder(" WHERE p.active ");
        if (f.categoryId() != null) {
            sql.append(" AND (c.id = :categoryId OR c.parent_id = :categoryId) ");
            params.put("categoryId", f.categoryId());
        }
        if (f.contextBrandSlug() != null) {
            sql.append(" AND b.slug = :contextBrand ");
            params.put("contextBrand", f.contextBrandSlug());
        }
        if (f.newArrivals()) {
            sql.append(" AND p.created_at > now() - interval '30 days' ");
        }
        if (f.onSale()) {
            sql.append(" AND EXISTS (SELECT 1 FROM product_variants sv WHERE sv.product_id = p.id AND sv.active"
                    + " AND sv.compare_at_price > sv.price) ");
        }
        if (f.featuredOnly()) {
            sql.append(" AND p.featured ");
        }
        if (f.q() != null) {
            sql.append("""
                     AND (p.search_vector @@ plainto_tsquery('simple', :q)
                          OR p.name ILIKE :like OR b.name ILIKE :like
                          OR EXISTS (SELECT 1 FROM product_variants qv WHERE qv.product_id = p.id AND qv.sku ILIKE :like))
                    """);
            params.put("q", f.q());
            params.put("like", "%" + f.q().replace("%", "\\%").replace("_", "\\_") + "%");
        }
        if (includeRefinements) {
            if (!f.brands().isEmpty()) {
                sql.append(" AND b.slug IN (:brands) ");
                params.put("brands", f.brands());
            }
            if (!f.options().isEmpty()) {
                sql.append(" AND EXISTS (SELECT 1 FROM product_variants ov WHERE ov.product_id = p.id AND ov.active"
                        + " AND ov.option_value IN (:options) AND ov.stock_on_hand - ov.stock_reserved > 0) ");
                params.put("options", f.options());
            }
        }
        return sql.toString();
    }

    private static String having(ProductFilter f, Map<String, Object> params) {
        StringBuilder sql = new StringBuilder();
        if (f.inStockOnly()) {
            sql.append(" AND SUM(v.stock_on_hand - v.stock_reserved) > 0 ");
        }
        if (f.minPrice() != null) {
            sql.append(" AND MIN(v.price) >= :minPrice ");
            params.put("minPrice", f.minPrice());
        }
        if (f.maxPrice() != null) {
            sql.append(" AND MIN(v.price) <= :maxPrice ");
            params.put("maxPrice", f.maxPrice());
        }
        return sql.isEmpty() ? "" : " HAVING TRUE " + sql;
    }

    private static String orderBy(ProductFilter f) {
        return switch (f.sort()) {
            case NEWEST -> " ORDER BY p.created_at DESC, p.id DESC";
            case PRICE_ASC -> " ORDER BY min_price ASC, p.id DESC";
            case PRICE_DESC -> " ORDER BY min_price DESC, p.id DESC";
            case FEATURED -> " ORDER BY (SUM(v.stock_on_hand - v.stock_reserved) > 0) DESC, p.featured DESC,"
                    + " p.created_at DESC, p.id DESC";
        };
    }

    private static ProductCardView mapCard(ResultSet rs, int row) throws SQLException {
        String opts = rs.getString("opts");
        Timestamp created = rs.getTimestamp("created_at");
        return new ProductCardView(
                rs.getLong("id"), rs.getString("slug"), rs.getString("name"),
                rs.getString("brand_name"), rs.getString("brand_slug"),
                rs.getString("cat_slug"), rs.getString("parent_slug"), rs.getString("option_name"),
                rs.getBoolean("featured"), created == null ? null : created.toInstant(),
                Money.of(rs.getBigDecimal("min_price")), Money.of(rs.getBigDecimal("max_price")),
                Money.of(rs.getBigDecimal("compare_at")), rs.getInt("available"),
                opts == null ? List.of() : Arrays.asList(opts.split("\\|")),
                rs.getString("image1"), rs.getString("image2"), rs.getBoolean("is_new"));
    }
}
