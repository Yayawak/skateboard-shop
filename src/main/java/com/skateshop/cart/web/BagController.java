package com.skateshop.cart.web;

import com.skateshop.cart.application.CartCookies;
import com.skateshop.cart.application.CartRef;
import com.skateshop.cart.application.CartService;
import com.skateshop.cart.application.CartView;
import com.skateshop.catalog.application.CatalogLookupService;
import com.skateshop.common.config.ShopProperties;
import com.skateshop.common.money.Money;
import com.skateshop.common.web.Htmx;
import com.skateshop.common.security.ShopUserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** UC-04 Manage bag. HTMX responses swap the drawer / bag body and update the header badge out-of-band. */
@Controller
class BagController {

    private final CartService carts;
    private final CatalogLookupService catalog;
    private final ShopProperties props;

    BagController(CartService carts, CatalogLookupService catalog, ShopProperties props) {
        this.carts = carts;
        this.catalog = catalog;
        this.props = props;
    }

    @GetMapping("/bag")
    String bag(@AuthenticationPrincipal ShopUserPrincipal me, HttpServletRequest request, Model model) {
        populate(ref(me, request), model);
        if (request.getSession(false) != null && request.getSession().getAttribute("bagCapped") != null) {
            request.getSession().removeAttribute("bagCapped");
            model.addAttribute("bagCapped", true);
        }
        return "storefront/bag";
    }

    /** Drawer contents (opened from the header icon). */
    @GetMapping("/bag/drawer")
    String drawer(@AuthenticationPrincipal ShopUserPrincipal me, HttpServletRequest request, Model model) {
        populate(ref(me, request), model);
        return "fragments/bag :: drawer";
    }

    @PostMapping("/bag/items")
    String add(@AuthenticationPrincipal ShopUserPrincipal me, @RequestParam long variantId,
               @RequestParam(defaultValue = "1") int qty, HttpServletRequest request, HttpServletResponse response,
               Model model) {
        CartRef ref = ref(me, request);
        UUID token = carts.addItem(ref, variantId, qty);
        if (!ref.isUser() && token != null && !token.equals(ref.guestToken())) {
            CartCookies.write(response, token, request.isSecure());
            ref = CartRef.guest(token);
        }
        if (!Htmx.isHtmx(request)) {
            return "redirect:/bag";
        }
        populate(ref, model);
        model.addAttribute("justAdded", catalog.snapshots(List.of(variantId)).get(variantId));
        return "fragments/bag :: drawerWithCount";
    }

    @PostMapping("/bag/items/{itemId}")
    String update(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable Long itemId, @RequestParam int qty,
                  HttpServletRequest request, Model model) {
        CartRef ref = ref(me, request);
        carts.updateQuantity(ref, itemId, qty);
        return afterChange(ref, request, model);
    }

    @PostMapping("/bag/items/{itemId}/delete")
    String remove(@AuthenticationPrincipal ShopUserPrincipal me, @PathVariable Long itemId,
                  HttpServletRequest request, Model model) {
        CartRef ref = ref(me, request);
        carts.removeItem(ref, itemId);
        return afterChange(ref, request, model);
    }

    private String afterChange(CartRef ref, HttpServletRequest request, Model model) {
        if (!Htmx.isHtmx(request)) {
            return "redirect:/bag";
        }
        populate(ref, model);
        return "storefront/bag :: bagBodyWithCount";
    }

    private void populate(CartRef ref, Model model) {
        CartView cart = carts.view(ref);
        Money threshold = new Money(props.shipping().freeThreshold());
        Money remaining = cart.subtotal().isLessThan(threshold) ? threshold.minus(cart.subtotal()) : Money.ZERO;
        int progress = threshold.isZero() ? 100 : (int) Math.min(100,
                cart.subtotal().amount().multiply(java.math.BigDecimal.valueOf(100))
                        .divide(threshold.amount(), 0, java.math.RoundingMode.DOWN).longValue());
        boolean oversize = cart.lines().stream()
                .anyMatch(l -> l.variant().shippingClass() == com.skateshop.catalog.domain.ShippingClass.OVERSIZE);
        Money estimatedShipping = cart.isEmpty() || remaining.isZero() ? Money.ZERO
                : new Money(oversize ? props.shipping().oversizeFee() : props.shipping().standardFee());
        model.addAttribute("cart", cart);
        model.addAttribute("bagCount", cart.itemCount());
        model.addAttribute("freeRemaining", remaining);
        model.addAttribute("freeProgress", progress);
        model.addAttribute("estimatedShipping", estimatedShipping);
        model.addAttribute("estimatedTotal", cart.subtotal().plus(estimatedShipping));
    }

    private static CartRef ref(ShopUserPrincipal me, HttpServletRequest request) {
        return CartCookies.resolve(me == null ? null : me.getId(), request);
    }
}
