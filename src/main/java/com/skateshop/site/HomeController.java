package com.skateshop.site;

import com.skateshop.catalog.application.CatalogQueryService;
import com.skateshop.common.error.NotFoundException;
import java.util.Set;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** Home (FR-CAT-09) and static content pages (FR-CMS-01). */
@Controller
class HomeController {

    private static final Set<String> PAGES = Set.of("how-to-order", "faq", "shipping", "contact", "about",
            "privacy", "terms");

    private final CatalogQueryService catalog;

    HomeController(CatalogQueryService catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/")
    String home(Model model) {
        model.addAttribute("banners", catalog.liveBanners());
        model.addAttribute("featured", catalog.featured(10));
        model.addAttribute("newArrivals", catalog.newArrivals(8));
        model.addAttribute("tiles", catalog.navigation());
        model.addAttribute("widths", catalog.deckWidths());
        model.addAttribute("brands", catalog.featuredBrands());
        return "storefront/home";
    }

    @GetMapping("/pages/{slug}")
    String page(@PathVariable String slug, Model model) {
        if (!PAGES.contains(slug)) {
            throw new NotFoundException("page");
        }
        model.addAttribute("page", slug);
        return "storefront/pages/" + slug;
    }
}
