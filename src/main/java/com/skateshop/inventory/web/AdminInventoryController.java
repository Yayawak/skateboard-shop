package com.skateshop.inventory.web;

import com.skateshop.common.web.Flash;
import com.skateshop.common.web.Messages;
import com.skateshop.common.security.ShopUserPrincipal;
import com.skateshop.inventory.application.InventoryService;
import java.math.BigDecimal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** UC-21: receive and adjust stock, with movement history per variant. */
@Controller
class AdminInventoryController {

    private final InventoryService inventory;
    private final Messages messages;

    AdminInventoryController(InventoryService inventory, Messages messages) {
        this.inventory = inventory;
        this.messages = messages;
    }

    @GetMapping("/admin/inventory")
    String overview(@RequestParam(required = false) String q, @RequestParam(defaultValue = "false") boolean low,
                    Model model) {
        model.addAttribute("rows", inventory.overview(q, low));
        model.addAttribute("q", q);
        model.addAttribute("low", low);
        model.addAttribute("nav", "inventory");
        return "admin/inventory/list";
    }

    @GetMapping("/admin/inventory/{variantId}")
    String variant(@PathVariable long variantId, Model model) {
        model.addAttribute("row", inventory.row(variantId));
        model.addAttribute("movements", inventory.movements(variantId));
        model.addAttribute("nav", "inventory");
        return "admin/inventory/variant";
    }

    @PostMapping("/admin/inventory/{variantId}/receive")
    String receive(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable long variantId,
                   @RequestParam int quantity, @RequestParam(required = false) BigDecimal unitCost,
                   @RequestParam(required = false) String note, RedirectAttributes attrs) {
        int after = inventory.receive(variantId, quantity, unitCost, note, me.getId());
        Flash.success(attrs, messages.get("admin.stock.received", quantity, after));
        return "redirect:/admin/inventory/" + variantId;
    }

    @PostMapping("/admin/inventory/{variantId}/adjust")
    String adjust(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable long variantId,
                  @RequestParam int delta, @RequestParam String reason, RedirectAttributes attrs) {
        int after = inventory.adjust(variantId, delta, reason, me.getId());
        Flash.success(attrs, messages.get("admin.stock.adjusted", after));
        return "redirect:/admin/inventory/" + variantId;
    }
}
