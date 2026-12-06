package com.skateshop.config;

import com.skateshop.cart.application.CartCookies;
import com.skateshop.cart.application.CartService;
import com.skateshop.common.security.ShopUserPrincipal;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.stereotype.Component;

/**
 * UC-06: after login, merge the guest bag into the account bag, then go back to where the user was — the saved
 * request (e.g. /checkout), or a same-site {@code redirect} form field. Absolute URLs are ignored (no open redirect).
 */
@Component
class LoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    static final String SESSION_BAG_CAPPED = "bagCapped";

    private final CartService carts;
    private final RequestCache requestCache = new HttpSessionRequestCache();

    LoginSuccessHandler(CartService carts) {
        this.carts = carts;
        setDefaultTargetUrl("/");
        setRequestCache(requestCache);
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws ServletException, IOException {
        if (authentication.getPrincipal() instanceof ShopUserPrincipal me) {
            CartCookies.read(request).ifPresent(token -> {
                if (carts.mergeGuestCart(token, me.getId())) {
                    request.getSession().setAttribute(SESSION_BAG_CAPPED, true);
                }
                CartCookies.clear(response);
            });
            String redirect = safeRedirect(request.getParameter("redirect"));
            if (redirect != null) {
                requestCache.removeRequest(request, response);
                clearAuthenticationAttributes(request);
                getRedirectStrategy().sendRedirect(request, response, redirect);
                return;
            }
            if (me.isAdmin() && requestCache.getRequest(request, response) == null) {
                clearAuthenticationAttributes(request);
                getRedirectStrategy().sendRedirect(request, response, "/admin");
                return;
            }
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }

    static String safeRedirect(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        boolean relative = value.startsWith("/") && !value.startsWith("//") && !value.contains("\\")
                && !value.contains("://");
        return relative ? value : null;
    }
}
