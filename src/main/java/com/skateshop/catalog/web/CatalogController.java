package com.skateshop.catalog.web;

import com.skateshop.catalog.application.CatalogQueryService;
import com.skateshop.catalog.application.CategoryNode;
import com.skateshop.catalog.application.Facets;
import com.skateshop.catalog.application.PageResult;
import com.skateshop.catalog.application.ProductCardView;
import com.skateshop.catalog.application.ProductDetailView;
import com.skateshop.catalog.application.ProductFilter;
import com.skateshop.common.error.NotFoundException;
import com.skateshop.common.web.Htmx;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** UC-01..03: category, brand, sale, new, search listings and product pages. */
@Controller
class CatalogController {

    private final CatalogQueryService catalog;

    CatalogController(CatalogQueryService catalog) {
        this.catalog = catalog;
    }

    /** Sidebar refinements from the query string (shared by all listing pages). */
    record Refinements(List<String> brand, List<String> opt, BigDecimal min, BigDecimal max, Boolean instock,
                       String sort, Integer page) {

        boolean inStockOnly() {
            return Boolean.TRUE.equals(instock);
        }

        int pageIndex() {
            return page == null ? 0 : Math.max(page, 0);
        }
    }

    @GetMapping("/c/{slug}")
    String category(@PathVariable String slug, Refinements r, HttpServletRequest request, Model model) {
        CategoryNode category = catalog.categoryBySlug(slug).orElseThrow(() -> new NotFoundException("category"));
        ProductFilter filter = filter(r, category.id(), null, false, false, null);
        model.addAttribute("category", category);
        model.addAttribute("parent", catalog.parentOf(category).orElse(null));
        model.addAttribute("title", category.name());
        return listing(filter, catalog.facets(filter, category), "/c/" + slug, request, model);
    }

    @GetMapping("/brands/{slug}")
    String brand(@PathVariable String slug, Refinements r, HttpServletRequest request, Model model) {
        var brand = catalog.brandBySlug(slug).orElseThrow(() -> new NotFoundException("brand"));
        ProductFilter filter = filter(r, null, slug, false, false, null);
        model.addAttribute("brand", brand);
        model.addAttribute("title", brand.name());
        Facets f = catalog.facets(filter, null);
        return listing(filter, new Facets(List.of(), f.options(), "ขนาด / หน้ากว้าง", List.of()), "/brands/" + slug,
                request, model);
    }

    @GetMapping("/sale")
    String sale(Refinements r, HttpServletRequest request, Model model) {
        ProductFilter filter = filter(r, null, null, true, false, null);
        model.addAttribute("title", "SALE");
        model.addAttribute("eyebrow", "ลดราคา");
        return listing(filter, catalog.facets(filter, null), "/sale", request, model);
    }

    @GetMapping("/new")
    String newArrivals(Refinements r, HttpServletRequest request, Model model) {
        ProductFilter filter = filter(r, null, null, false, true, null);
        model.addAttribute("title", "NEW ARRIVALS");
        model.addAttribute("eyebrow", "เข้าใหม่ 30 วันล่าสุด");
        return listing(filter, catalog.facets(filter, null), "/new", request, model);
    }

    @GetMapping("/shop")
    String all(Refinements r, HttpServletRequest request, Model model) {
        ProductFilter filter = filter(r, null, null, false, false, null);
        model.addAttribute("title", "ALL PRODUCTS");
        model.addAttribute("eyebrow", "สินค้าทั้งหมด");
        return listing(filter, catalog.facets(filter, null), "/shop", request, model);
    }

    @GetMapping("/search")
    String search(@RequestParam(required = false) String q, Refinements r, HttpServletRequest request, Model model) {
        ProductFilter filter = filter(r, null, null, false, false, q);
        model.addAttribute("title", q == null || q.isBlank() ? "ค้นหา" : "“" + q.trim() + "”");
        model.addAttribute("eyebrow", "ผลการค้นหา");
        model.addAttribute("q", q);
        return listing(filter, catalog.facets(filter, null), "/search", request, model);
    }

    /** Header search dropdown (HTMX, keyup delay). */
    @GetMapping("/search/suggest")
    String suggest(@RequestParam(required = false) String q, Model model) {
        List<ProductCardView> items = q == null || q.trim().length() < 2 ? List.of()
                : catalog.search(filter(new Refinements(null, null, null, null, false, null, 0), null, null, false,
                        false, q).withSize(6)).items();
        model.addAttribute("items", items);
        model.addAttribute("q", q);
        return "fragments/search :: suggestions";
    }

    @GetMapping("/brands")
    String brands(Model model) {
        var all = catalog.brands();
        Map<String, List<com.skateshop.catalog.application.BrandView>> byLetter = all.stream()
                .collect(Collectors.groupingBy(b -> b.initial(), TreeMap::new, Collectors.toList()));
        model.addAttribute("featured", all.stream().filter(b -> b.featured()).toList());
        model.addAttribute("byLetter", byLetter);
        return "storefront/brands";
    }

    @GetMapping("/p/{slug}")
    String product(@PathVariable String slug, Model model) {
        ProductDetailView product = catalog.productDetail(slug);
        model.addAttribute("product", product);
        model.addAttribute("related", catalog.related(product, 4));
        return "storefront/pdp";
    }

    @GetMapping("/p/{slug}/quick-view")
    String quickView(@PathVariable String slug, Model model) {
        model.addAttribute("product", catalog.productDetail(slug));
        return "storefront/pdp :: quickView";
    }

    private String listing(ProductFilter filter, Facets facets, String basePath, HttpServletRequest request,
                           Model model) {
        PageResult<ProductCardView> page = catalog.search(filter);
        model.addAttribute("page", page);
        model.addAttribute("filter", filter);
        model.addAttribute("facets", facets);
        model.addAttribute("basePath", basePath);
        model.addAttribute("sorts", ProductFilter.Sort.values());
        if (Htmx.isHtmx(request)) {
            boolean loadMore = "load-more".equals(request.getHeader("HX-Trigger-Name")) || filter.page() > 0;
            return loadMore ? "storefront/plp :: more" : "storefront/plp :: results";
        }
        return "storefront/plp";
    }

    private static ProductFilter filter(Refinements r, Long categoryId, String brandSlug, boolean sale,
                                        boolean newest, String q) {
        return new ProductFilter(categoryId, brandSlug, sale, newest, q, r.brand(), r.opt(), r.min(), r.max(),
                r.inStockOnly(), false, ProductFilter.Sort.parse(r.sort()), r.pageIndex(), ProductFilter.DEFAULT_SIZE);
    }
}
