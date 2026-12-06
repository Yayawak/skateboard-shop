package com.skateshop.catalog.application;

import com.skateshop.catalog.domain.Banner;
import com.skateshop.catalog.domain.Category;
import com.skateshop.catalog.domain.Product;
import com.skateshop.catalog.domain.ProductImage;
import com.skateshop.catalog.domain.ShippingClass;
import com.skateshop.catalog.infra.BannerRepository;
import com.skateshop.catalog.infra.BrandRepository;
import com.skateshop.catalog.infra.CategoryRepository;
import com.skateshop.catalog.infra.ProductRepository;
import com.skateshop.catalog.infra.ProductSearchRepository;
import com.skateshop.common.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Storefront read side (UC-01..03). Returns view records only — templates never see entities. */
@Service
@Transactional(readOnly = true)
public class CatalogQueryService {

    private final ProductSearchRepository search;
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final BannerRepository banners;
    private final Clock clock;
    private final AtomicReference<List<CategoryNode>> navCache = new AtomicReference<>();

    public CatalogQueryService(ProductSearchRepository search, ProductRepository products,
                               CategoryRepository categories, BrandRepository brands, BannerRepository banners,
                               Clock clock) {
        this.search = search;
        this.products = products;
        this.categories = categories;
        this.brands = brands;
        this.banners = banners;
        this.clock = clock;
    }

    public PageResult<ProductCardView> search(ProductFilter filter) {
        return search.search(filter);
    }

    public Facets facets(ProductFilter filter, CategoryNode category) {
        String optionLabel = filter.categoryId() == null ? null : optionLabelFor(category);
        Facets f = search.facets(filter, optionLabel);
        List<CategoryNode> subs = category == null ? List.of()
                : !category.children().isEmpty() ? category.children()
                : siblingsOf(category);
        return new Facets(f.brands(), f.options(), optionLabel == null ? "ตัวเลือก" : optionLabel, subs);
    }

    public List<ProductCardView> featured(int limit) {
        return search.search(ProductFilter.all().featured().withSize(limit)).items();
    }

    public List<ProductCardView> newArrivals(int limit) {
        return search.search(ProductFilter.all().withSort(ProductFilter.Sort.NEWEST).withSize(limit)).items();
    }

    public List<ProductCardView> related(ProductDetailView product, int limit) {
        CategoryNode cat = categoryBySlug(product.categorySlug()).orElse(null);
        if (cat == null) {
            return List.of();
        }
        return search.search(ProductFilter.all().inCategory(cat.id()).withSize(limit + 1)).items().stream()
                .filter(p -> p.id() != product.id())
                .limit(limit)
                .toList();
    }

    public ProductDetailView productDetail(String slug) {
        Product p = products.findBySlugWithRefs(slug)
                .filter(Product::isActive)
                .orElseThrow(() -> new NotFoundException("product"));
        Category c = p.getCategory();
        Category parent = c.getParent();
        List<ProductDetailView.Variant> variants = p.getVariants().stream()
                .filter(v -> v.isActive())
                .map(v -> new ProductDetailView.Variant(v.getId(), v.getSku(), v.getOptionValue(), v.getPrice(),
                        v.getCompareAtPrice(), v.available()))
                .toList();
        if (variants.isEmpty()) {
            throw new NotFoundException("product");
        }
        return new ProductDetailView(p.getId(), p.getSlug(), p.getName(), p.getDescription(),
                p.getBrand().getName(), p.getBrand().getSlug(), c.getName(), c.getSlug(),
                parent == null ? null : parent.getName(), parent == null ? null : parent.getSlug(),
                p.getOptionName(), p.getShippingClass() == ShippingClass.OVERSIZE,
                p.getImages().stream().map(ProductImage::getStorageKey).toList(), variants);
    }

    /** Mega menu / sidebar tree, cached in memory and evicted when admins change categories. */
    public List<CategoryNode> navigation() {
        List<CategoryNode> cached = navCache.get();
        if (cached != null) {
            return cached;
        }
        List<Category> all = categories.findAllOrdered();
        Map<Long, List<CategoryNode>> childrenByParent = new LinkedHashMap<>();
        for (Category c : all) {
            if (c.getParent() != null) {
                childrenByParent.computeIfAbsent(c.getParent().getId(), k -> new ArrayList<>())
                        .add(new CategoryNode(c.getId(), c.getName(), c.getSlug(), c.getParent().getId(),
                                c.getSortOrder(), List.of()));
            }
        }
        List<CategoryNode> tree = all.stream()
                .filter(c -> c.getParent() == null)
                .map(c -> new CategoryNode(c.getId(), c.getName(), c.getSlug(), null, c.getSortOrder(),
                        List.copyOf(childrenByParent.getOrDefault(c.getId(), List.of()))))
                .toList();
        navCache.set(tree);
        return tree;
    }

    public void evictNavigation() {
        navCache.set(null);
    }

    public Optional<CategoryNode> categoryBySlug(String slug) {
        return flatCategories().filter(c -> c.slug().equals(slug)).findFirst();
    }

    public Optional<CategoryNode> parentOf(CategoryNode node) {
        if (node == null || node.parentId() == null) {
            return Optional.empty();
        }
        return navigation().stream().filter(c -> c.id().equals(node.parentId())).findFirst();
    }

    public List<BrandView> brands() {
        Map<Long, Long> counts = search.productCountsByBrand();
        return brands.findAllByOrderByNameAsc().stream()
                .map(b -> new BrandView(b.getId(), b.getName(), b.getSlug(), b.getLogoKey(), b.isFeatured(),
                        counts.getOrDefault(b.getId(), 0L)))
                .toList();
    }

    public List<BrandView> featuredBrands() {
        return brands().stream().filter(BrandView::featured).toList();
    }

    public Optional<BrandView> brandBySlug(String slug) {
        return brands().stream().filter(b -> b.slug().equals(slug)).findFirst();
    }

    public List<BannerView> liveBanners() {
        Instant now = Instant.now(clock);
        return banners.findAllByOrderBySortOrderAscIdAsc().stream()
                .filter(b -> b.isLive(now))
                .map(BannerView::of)
                .toList();
    }

    /** "Shop by width" — deck widths that are actually in stock right now. */
    public List<String> deckWidths() {
        List<Long> deckCategoryIds = flatCategories()
                .filter(c -> c.slug().contains("deck") || c.slug().contains("complete"))
                .map(CategoryNode::id)
                .toList();
        return search.optionValuesInCategories(deckCategoryIds).stream()
                .sorted(Comparator.comparingDouble(CatalogQueryService::leadingNumber))
                .toList();
    }

    public Optional<CategoryNode> deckCategory() {
        return categoryBySlug("decks");
    }

    private Stream<CategoryNode> flatCategories() {
        return navigation().stream().flatMap(c -> Stream.concat(Stream.of(c), c.children().stream()));
    }

    private List<CategoryNode> siblingsOf(CategoryNode node) {
        return parentOf(node).map(CategoryNode::children).orElse(List.of());
    }

    private String optionLabelFor(CategoryNode category) {
        if (category == null) {
            return null;
        }
        String slug = category.slug();
        if (slug.contains("deck") || slug.contains("complete") || slug.contains("skateboard")) {
            return "หน้ากว้าง";
        }
        return "ขนาด";
    }

    private static double leadingNumber(String s) {
        var m = java.util.regex.Pattern.compile("[0-9]+(\\.[0-9]+)?").matcher(s);
        return m.find() ? Double.parseDouble(m.group()) : Double.MAX_VALUE;
    }

    /** Banner entity access for admin services in this module. */
    Optional<Banner> bannerEntity(Long id) {
        return banners.findById(id);
    }
}
