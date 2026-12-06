package com.skateshop.catalog.application;

import com.skateshop.catalog.domain.Banner;
import com.skateshop.catalog.domain.Brand;
import com.skateshop.catalog.domain.Category;
import com.skateshop.catalog.infra.BannerRepository;
import com.skateshop.catalog.infra.BrandRepository;
import com.skateshop.catalog.infra.CategoryRepository;
import com.skateshop.catalog.infra.ProductRepository;
import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.NotFoundException;
import com.skateshop.storage.application.FileStorage;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** Categories, brands and home banners (FR-ADM-03, UC-28). */
@Service
public class TaxonomyAdminService {

    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final BannerRepository banners;
    private final ProductRepository products;
    private final FileStorage storage;
    private final CatalogQueryService catalog;

    public TaxonomyAdminService(CategoryRepository categories, BrandRepository brands, BannerRepository banners,
                                ProductRepository products, FileStorage storage, CatalogQueryService catalog) {
        this.categories = categories;
        this.brands = brands;
        this.banners = banners;
        this.products = products;
        this.storage = storage;
        this.catalog = catalog;
    }

    // ---------- categories ----------

    @Transactional
    public Long saveCategory(Long id, String name, String slug, Long parentId, int sortOrder) {
        Category parent = parentId == null ? null
                : categories.findById(parentId).orElseThrow(() -> new NotFoundException("category"));
        String finalSlug = slug == null || slug.isBlank() ? Slugs.slugify(name) : Slugs.slugify(slug);
        Category category;
        if (id == null) {
            if (categories.existsBySlug(finalSlug)) {
                throw new DomainException("error.slug.taken", finalSlug);
            }
            category = categories.save(new Category(name, finalSlug, parent, sortOrder));
        } else {
            category = categories.findById(id).orElseThrow(() -> new NotFoundException("category"));
            if (parent != null && parent.getId().equals(id)) {
                throw new DomainException("error.category.selfParent");
            }
            categories.findBySlug(finalSlug).filter(c -> !c.getId().equals(id)).ifPresent(c -> {
                throw new DomainException("error.slug.taken", finalSlug);
            });
            category.update(name, finalSlug, parent, sortOrder);
        }
        catalog.evictNavigation();
        return category.getId();
    }

    @Transactional
    public void deleteCategory(Long id) {
        if (products.countByCategoryId(id) > 0) {
            throw new DomainException("error.category.inUse");
        }
        boolean hasChildren = categories.findAll().stream()
                .anyMatch(c -> c.getParent() != null && c.getParent().getId().equals(id));
        if (hasChildren) {
            throw new DomainException("error.category.hasChildren");
        }
        categories.deleteById(id);
        catalog.evictNavigation();
    }

    // ---------- brands ----------

    @Transactional
    public Long saveBrand(Long id, String name, boolean featured, MultipartFile logo) {
        String slug = Slugs.slugify(name);
        Brand brand;
        if (id == null) {
            if (brands.existsBySlug(slug)) {
                throw new DomainException("error.slug.taken", slug);
            }
            brand = brands.save(new Brand(name, slug, featured));
        } else {
            brand = brands.findById(id).orElseThrow(() -> new NotFoundException("brand"));
            brands.findBySlug(slug).filter(b -> !b.getId().equals(id)).ifPresent(b -> {
                throw new DomainException("error.slug.taken", slug);
            });
            brand.update(name, slug, featured);
        }
        if (logo != null && !logo.isEmpty()) {
            brand.setLogoKey(storage.storePublic(logo, "brands").key());
        }
        return brand.getId();
    }

    @Transactional
    public void deleteBrand(Long id) {
        if (products.countByBrandId(id) > 0) {
            throw new DomainException("error.brand.inUse");
        }
        brands.deleteById(id);
    }

    // ---------- banners ----------

    @Transactional(readOnly = true)
    public List<BannerView> allBanners() {
        return banners.findAllByOrderBySortOrderAscIdAsc().stream().map(BannerView::of).toList();
    }

    @Transactional(readOnly = true)
    public BannerView banner(Long id) {
        return banners.findById(id).map(BannerView::of).orElseThrow(() -> new NotFoundException("banner"));
    }

    @Transactional
    public Long saveBanner(Long id, BannerView data, MultipartFile image) {
        Banner banner = id == null ? new Banner()
                : banners.findById(id).orElseThrow(() -> new NotFoundException("banner"));
        banner.update(data.eyebrow(), data.title(), data.subtitle(), data.linkUrl(), data.ctaLabel(), data.theme(),
                data.videoUrl(), data.sortOrder(), data.active());
        if (image != null && !image.isEmpty()) {
            banner.setImageKey(storage.storePublic(image, "banners").key());
        }
        return banners.save(banner).getId();
    }

    @Transactional
    public void deleteBanner(Long id) {
        banners.deleteById(id);
    }
}
