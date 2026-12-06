package com.skateshop.site;

import com.skateshop.cart.application.CartCookies;
import com.skateshop.cart.application.CartService;
import com.skateshop.catalog.application.CatalogQueryService;
import com.skateshop.common.config.ShopProperties;
import com.skateshop.common.security.ShopUserPrincipal;
import com.skateshop.common.web.Htmx;
import com.skateshop.ordering.application.OrderQueryService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Data every storefront page needs: shop info, mega menu, bag badge, unpaid-order reminder. */
@ControllerAdvice
class LayoutModelAdvice {

    private final ShopProperties props;
    private final CatalogQueryService catalog;
    private final CartService carts;
    private final OrderQueryService orders;

    LayoutModelAdvice(ShopProperties props, CatalogQueryService catalog, CartService carts, OrderQueryService orders) {
        this.props = props;
        this.catalog = catalog;
        this.carts = carts;
        this.orders = orders;
    }

    @ModelAttribute
    void layout(Model model, HttpServletRequest request, @AuthenticationPrincipal ShopUserPrincipal me) {
        model.addAttribute("shop", props);
        if (Htmx.isHtmx(request)) {
            return;
        }
        String path = request.getRequestURI();
        model.addAttribute("currentPath", path);
        if (path.startsWith("/admin") || path.startsWith("/media")) {
            return;
        }
        model.addAttribute("navCategories", catalog.navigation());
        model.addAttribute("navBrands", catalog.featuredBrands());
        model.addAttribute("bagCount", carts.count(CartCookies.resolve(me == null ? null : me.getId(), request)));
        model.addAttribute("freeShippingThreshold", props.shipping().freeThreshold());
        if (me != null && !me.isAdmin()) {
            orders.pendingPaymentFor(me.getId()).ifPresent(o -> model.addAttribute("pendingOrder", o));
        }
    }
}
