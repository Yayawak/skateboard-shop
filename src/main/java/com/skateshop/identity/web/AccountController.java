package com.skateshop.identity.web;

import com.skateshop.common.error.BusinessException;
import com.skateshop.common.web.Flash;
import com.skateshop.common.web.Messages;
import com.skateshop.identity.application.AddressForm;
import com.skateshop.identity.application.AddressService;
import com.skateshop.common.security.ShopUserPrincipal;
import com.skateshop.identity.application.UserService;
import com.skateshop.identity.application.UserView;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** FR-IDN-03/04: profile, password and address book. */
@Controller
class AccountController {

    private final UserService users;
    private final AddressService addresses;
    private final Messages messages;

    AccountController(UserService users, AddressService addresses, Messages messages) {
        this.users = users;
        this.addresses = addresses;
        this.messages = messages;
    }

    @GetMapping("/account")
    String account() {
        return "redirect:/account/orders";
    }

    @GetMapping("/account/profile")
    String profile(@AuthenticationPrincipal ShopUserPrincipal me, Model model) {
        UserView user = users.get(me.getId());
        model.addAttribute("user", user);
        model.addAttribute("section", "profile");
        return "account/profile";
    }

    @PostMapping("/account/profile")
    String updateProfile(@AuthenticationPrincipal ShopUserPrincipal me, @RequestParam String fullName,
                         @RequestParam(required = false) String phone, RedirectAttributes attrs) {
        if (fullName == null || fullName.isBlank()) {
            Flash.error(attrs, messages.get("validation.required"));
        } else {
            users.updateProfile(me.getId(), fullName, phone);
            Flash.success(attrs, messages.get("account.profile.saved"));
        }
        return "redirect:/account/profile";
    }

    @PostMapping("/account/password")
    String changePassword(@AuthenticationPrincipal ShopUserPrincipal me, @RequestParam String currentPassword,
                          @RequestParam String newPassword, RedirectAttributes attrs) {
        if (newPassword == null || newPassword.length() < 8) {
            Flash.error(attrs, messages.get("validation.password.size"));
            return "redirect:/account/profile";
        }
        try {
            users.changePassword(me.getId(), currentPassword, newPassword);
            Flash.success(attrs, messages.get("account.password.changed"));
        } catch (BusinessException e) {
            Flash.error(attrs, messages.of(e));
        }
        return "redirect:/account/profile";
    }

    // ---------- addresses ----------

    @GetMapping("/account/addresses")
    String addressBook(@AuthenticationPrincipal ShopUserPrincipal me, Model model) {
        model.addAttribute("addresses", addresses.list(me.getId()));
        model.addAttribute("section", "addresses");
        return "account/addresses";
    }

    @GetMapping("/account/addresses/new")
    String newAddress(@RequestParam(required = false) String returnTo, Model model) {
        model.addAttribute("form", new AddressForm());
        model.addAttribute("returnTo", safe(returnTo));
        model.addAttribute("section", "addresses");
        return "account/address-form";
    }

    @PostMapping("/account/addresses")
    String createAddress(@AuthenticationPrincipal ShopUserPrincipal me, @Valid @ModelAttribute("form") AddressForm form,
                         BindingResult binding, @RequestParam(required = false) String returnTo, Model model,
                         RedirectAttributes attrs) {
        if (binding.hasErrors()) {
            model.addAttribute("returnTo", safe(returnTo));
            model.addAttribute("section", "addresses");
            return "account/address-form";
        }
        var created = addresses.create(me.getId(), form);
        Flash.success(attrs, messages.get("account.address.saved"));
        String back = safe(returnTo);
        if (back != null) {
            return "redirect:" + back + (back.contains("?") ? "&" : "?") + "address=" + created.id();
        }
        return "redirect:/account/addresses";
    }

    @GetMapping("/account/addresses/{id}/edit")
    String editAddress(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable Long id, Model model) {
        model.addAttribute("form", AddressForm.of(addresses.getForUser(id, me.getId())));
        model.addAttribute("addressId", id);
        model.addAttribute("section", "addresses");
        return "account/address-form";
    }

    @PostMapping("/account/addresses/{id}")
    String updateAddress(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable Long id,
                         @Valid @ModelAttribute("form") AddressForm form, BindingResult binding, Model model,
                         RedirectAttributes attrs) {
        if (binding.hasErrors()) {
            model.addAttribute("addressId", id);
            model.addAttribute("section", "addresses");
            return "account/address-form";
        }
        addresses.update(id, me.getId(), form);
        Flash.success(attrs, messages.get("account.address.saved"));
        return "redirect:/account/addresses";
    }

    @PostMapping("/account/addresses/{id}/default")
    String makeDefault(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable Long id) {
        addresses.makeDefault(id, me.getId());
        return "redirect:/account/addresses";
    }

    @PostMapping("/account/addresses/{id}/delete")
    String deleteAddress(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable Long id,
                         RedirectAttributes attrs) {
        addresses.delete(id, me.getId());
        Flash.success(attrs, messages.get("account.address.deleted"));
        return "redirect:/account/addresses";
    }

    private static String safe(String path) {
        return path != null && path.startsWith("/") && !path.startsWith("//") ? path : null;
    }
}
