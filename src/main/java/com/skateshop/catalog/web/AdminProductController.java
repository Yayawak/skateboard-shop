package com.skateshop.catalog.web;

import com.skateshop.catalog.application.CatalogQueryService;
import com.skateshop.catalog.application.ProductAdminService;
import com.skateshop.catalog.application.ProductForm;
import com.skateshop.catalog.domain.ShippingClass;
import com.skateshop.common.error.BusinessException;
import com.skateshop.common.web.Flash;
import com.skateshop.common.web.Messages;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** UC-20: product list + editor with inline variants (HTMX "add row") and image management. */
@Controller
class AdminProductController {

    private final ProductAdminService products;
    private final CatalogQueryService catalog;
    private final Messages messages;

    AdminProductController(ProductAdminService products, CatalogQueryService catalog, Messages messages) {
        this.products = products;
        this.catalog = catalog;
        this.messages = messages;
    }

    @ModelAttribute("nav")
    String nav() {
        return "products";
    }

    @GetMapping("/admin/products")
    String list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", products.list(q, Math.max(page, 0), 30));
        model.addAttribute("q", q);
        return "admin/products/list";
    }

    @GetMapping("/admin/products/new")
    String newProduct(Model model) {
        return editor(new ProductForm(), model);
    }

    @PostMapping("/admin/products")
    String create(@Valid @ModelAttribute("form") ProductForm form, BindingResult binding, Model model,
                  RedirectAttributes attrs) {
        if (binding.hasErrors()) {
            return editor(form, model);
        }
        try {
            Long id = products.create(form);
            Flash.success(attrs, messages.get("admin.product.created"));
            return "redirect:/admin/products/" + id;
        } catch (BusinessException e) {
            model.addAttribute("formError", messages.of(e));
            return editor(form, model);
        }
    }

    @GetMapping("/admin/products/{id}")
    String edit(@PathVariable Long id, Model model) {
        model.addAttribute("images", products.images(id));
        return editor(products.getForm(id), model);
    }

    @PostMapping("/admin/products/{id}")
    String update(@PathVariable Long id, @Valid @ModelAttribute("form") ProductForm form, BindingResult binding,
                  Model model, RedirectAttributes attrs) {
        form.setId(id);
        if (binding.hasErrors()) {
            model.addAttribute("images", products.images(id));
            return editor(form, model);
        }
        try {
            products.update(id, form);
            Flash.success(attrs, messages.get("admin.saved"));
            return "redirect:/admin/products/" + id;
        } catch (BusinessException e) {
            model.addAttribute("formError", messages.of(e));
            model.addAttribute("images", products.images(id));
            return editor(form, model);
        }
    }

    /** HTMX: append an empty variant row with the next index. */
    @GetMapping("/admin/products/variant-row")
    String variantRow(@RequestParam int index, Model model) {
        ProductForm form = new ProductForm();
        while (form.getVariants().size() <= index) {
            form.getVariants().add(new ProductForm.VariantForm());
        }
        model.addAttribute("form", form);
        model.addAttribute("i", index);
        return "admin/products/edit :: variantRow";
    }

    @PostMapping("/admin/products/{id}/images")
    String uploadImages(@PathVariable Long id, @RequestParam("files") List<MultipartFile> files,
                        RedirectAttributes attrs) {
        products.addImages(id, files);
        Flash.success(attrs, messages.get("admin.images.uploaded"));
        return "redirect:/admin/products/" + id + "#images";
    }

    @PostMapping("/admin/products/{id}/images/{imageId}/delete")
    String deleteImage(@PathVariable Long id, @PathVariable Long imageId) {
        products.removeImage(id, imageId);
        return "redirect:/admin/products/" + id + "#images";
    }

    @PostMapping("/admin/products/{id}/images/{imageId}/up")
    String moveImageUp(@PathVariable Long id, @PathVariable Long imageId) {
        products.moveImageUp(id, imageId);
        return "redirect:/admin/products/" + id + "#images";
    }

    private String editor(ProductForm form, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("categories", catalog.navigation());
        model.addAttribute("brands", catalog.brands());
        model.addAttribute("shippingClasses", ShippingClass.values());
        return "admin/products/edit";
    }
}
