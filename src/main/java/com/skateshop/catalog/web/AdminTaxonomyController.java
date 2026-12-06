package com.skateshop.catalog.web;

import com.skateshop.catalog.application.BannerView;
import com.skateshop.catalog.application.CatalogQueryService;
import com.skateshop.catalog.application.TaxonomyAdminService;
import com.skateshop.common.web.Flash;
import com.skateshop.common.web.Messages;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** FR-ADM-03 / UC-28: categories, brands, home banners. */
@Controller
class AdminTaxonomyController {

    private final TaxonomyAdminService taxonomy;
    private final CatalogQueryService catalog;
    private final Messages messages;

    AdminTaxonomyController(TaxonomyAdminService taxonomy, CatalogQueryService catalog, Messages messages) {
        this.taxonomy = taxonomy;
        this.catalog = catalog;
        this.messages = messages;
    }

    @GetMapping("/admin/categories")
    String categories(Model model) {
        model.addAttribute("tree", catalog.navigation());
        model.addAttribute("nav", "categories");
        return "admin/categories";
    }

    @PostMapping("/admin/categories")
    String saveCategory(@RequestParam(required = false) Long id, @RequestParam String name,
                        @RequestParam(required = false) String slug, @RequestParam(required = false) Long parentId,
                        @RequestParam(defaultValue = "0") int sortOrder, RedirectAttributes attrs) {
        taxonomy.saveCategory(id, name, slug, parentId, sortOrder);
        Flash.success(attrs, messages.get("admin.saved"));
        return "redirect:/admin/categories";
    }

    @PostMapping("/admin/categories/{id}/delete")
    String deleteCategory(@PathVariable Long id, RedirectAttributes attrs) {
        taxonomy.deleteCategory(id);
        Flash.success(attrs, messages.get("admin.deleted"));
        return "redirect:/admin/categories";
    }

    @GetMapping("/admin/brands")
    String brands(Model model) {
        model.addAttribute("brands", catalog.brands());
        model.addAttribute("nav", "brands");
        return "admin/brands";
    }

    @PostMapping("/admin/brands")
    String saveBrand(@RequestParam(required = false) Long id, @RequestParam String name,
                     @RequestParam(defaultValue = "false") boolean featured,
                     @RequestParam(required = false) MultipartFile logo, RedirectAttributes attrs) {
        taxonomy.saveBrand(id, name, featured, logo);
        Flash.success(attrs, messages.get("admin.saved"));
        return "redirect:/admin/brands";
    }

    @PostMapping("/admin/brands/{id}/delete")
    String deleteBrand(@PathVariable Long id, RedirectAttributes attrs) {
        taxonomy.deleteBrand(id);
        Flash.success(attrs, messages.get("admin.deleted"));
        return "redirect:/admin/brands";
    }

    @GetMapping("/admin/banners")
    String banners(Model model) {
        model.addAttribute("banners", taxonomy.allBanners());
        model.addAttribute("nav", "banners");
        return "admin/banners";
    }

    @GetMapping("/admin/banners/{id}")
    String editBanner(@PathVariable Long id, Model model) {
        model.addAttribute("banners", taxonomy.allBanners());
        model.addAttribute("editing", taxonomy.banner(id));
        model.addAttribute("nav", "banners");
        return "admin/banners";
    }

    @PostMapping("/admin/banners")
    String saveBanner(@RequestParam(required = false) Long id, @RequestParam(required = false) String eyebrow,
                      @RequestParam String title, @RequestParam(required = false) String subtitle,
                      @RequestParam(required = false) String linkUrl, @RequestParam(required = false) String ctaLabel,
                      @RequestParam(defaultValue = "DARK") String theme,
                      @RequestParam(required = false) String videoUrl, @RequestParam(defaultValue = "0") int sortOrder,
                      @RequestParam(defaultValue = "false") boolean active,
                      @RequestParam(required = false) MultipartFile image, RedirectAttributes attrs) {
        taxonomy.saveBanner(id, new BannerView(id, eyebrow, title, subtitle, null, videoUrl, linkUrl, ctaLabel, theme,
                sortOrder, active), image);
        Flash.success(attrs, messages.get("admin.saved"));
        return "redirect:/admin/banners";
    }

    @PostMapping("/admin/banners/{id}/delete")
    String deleteBanner(@PathVariable Long id, RedirectAttributes attrs) {
        taxonomy.deleteBanner(id);
        Flash.success(attrs, messages.get("admin.deleted"));
        return "redirect:/admin/banners";
    }
}
