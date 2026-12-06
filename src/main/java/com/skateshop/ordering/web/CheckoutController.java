package com.skateshop.ordering.web;

import com.skateshop.common.config.ShopProperties;
import com.skateshop.common.error.BusinessException;
import com.skateshop.common.security.ShopUserPrincipal;
import com.skateshop.common.web.Flash;
import com.skateshop.common.web.Messages;
import com.skateshop.ordering.application.CheckoutService;
import com.skateshop.ordering.application.CheckoutView;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** UC-08. Login is enforced by SecurityConfig (/checkout/**). */
@Controller
class CheckoutController {

    private final CheckoutService checkout;
    private final Messages messages;
    private final ShopProperties props;

    CheckoutController(CheckoutService checkout, Messages messages, ShopProperties props) {
        this.checkout = checkout;
        this.messages = messages;
        this.props = props;
    }

    @GetMapping("/checkout")
    String checkout(@AuthenticationPrincipal ShopUserPrincipal me, @RequestParam(required = false) Long address,
                    Model model, RedirectAttributes attrs) {
        CheckoutView view = checkout.prepare(me.getId(), address);
        if (view.cart().isEmpty()) {
            return "redirect:/bag";
        }
        if (view.cart().hasIssues()) {
            Flash.error(attrs, messages.get("checkout.fixBag"));
            return "redirect:/bag";
        }
        model.addAttribute("checkout", view);
        model.addAttribute("bank", props.bank());
        return "storefront/checkout";
    }

    @PostMapping("/checkout")
    String place(@AuthenticationPrincipal ShopUserPrincipal me, @RequestParam(required = false) Long addressId,
                 @RequestParam UUID checkoutToken, RedirectAttributes attrs) {
        if (addressId == null) {
            Flash.error(attrs, messages.get("checkout.addressRequired"));
            return "redirect:/checkout";
        }
        try {
            String orderNumber = checkout.placeOrder(me.getId(), addressId, checkoutToken);
            return "redirect:/orders/" + orderNumber + "/pay?placed";
        } catch (DataIntegrityViolationException e) {
            // double submit raced on the unique checkout token → show the order that won (FR-ORD-06)
            return checkout.findByToken(me.getId(), checkoutToken)
                    .map(no -> "redirect:/orders/" + no + "/pay")
                    .orElseThrow(() -> e);
        } catch (BusinessException e) {
            Flash.error(attrs, messages.of(e));
            return "redirect:/checkout?address=" + addressId;
        }
    }
}
