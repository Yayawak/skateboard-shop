package com.skateshop.ordering.application;

import com.skateshop.cart.application.CartView;
import com.skateshop.identity.application.AddressView;
import java.util.List;
import java.util.UUID;

/** Everything the single-page checkout needs (UC-08 step 1–3). */
public record CheckoutView(CartView cart, List<AddressView> addresses, Long selectedAddressId,
                           PricingService.Quote quote, UUID checkoutToken) {

    public boolean canPlace() {
        return cart.checkoutReady() && selectedAddressId != null;
    }
}
