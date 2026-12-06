package com.skateshop.ordering.application;

import com.skateshop.cart.application.CartRef;
import com.skateshop.cart.application.CartService;
import com.skateshop.cart.application.CartView;
import com.skateshop.catalog.application.CatalogLookupService;
import com.skateshop.catalog.application.VariantSnapshot;
import com.skateshop.common.config.ShopProperties;
import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.OutOfStockException;
import com.skateshop.identity.application.AddressService;
import com.skateshop.identity.application.AddressView;
import com.skateshop.inventory.application.InventoryService;
import com.skateshop.inventory.domain.StockLine;
import com.skateshop.ordering.domain.AddressSnapshot;
import com.skateshop.ordering.domain.Order;
import com.skateshop.ordering.domain.OrderItem;
import com.skateshop.ordering.domain.Payment;
import com.skateshop.ordering.infra.OrderRepository;
import com.skateshop.ordering.infra.PaymentRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-08 Checkout & place order — see docs/05 §2 for the sequence. */
@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    private final CartService carts;
    private final CatalogLookupService catalog;
    private final AddressService addresses;
    private final InventoryService inventory;
    private final PricingService pricing;
    private final OrderNumberGenerator numbers;
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final ShopProperties props;
    private final Clock clock;

    public CheckoutService(CartService carts, CatalogLookupService catalog, AddressService addresses,
                           InventoryService inventory, PricingService pricing, OrderNumberGenerator numbers,
                           OrderRepository orders, PaymentRepository payments, ShopProperties props, Clock clock) {
        this.carts = carts;
        this.catalog = catalog;
        this.addresses = addresses;
        this.inventory = inventory;
        this.pricing = pricing;
        this.numbers = numbers;
        this.orders = orders;
        this.payments = payments;
        this.props = props;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CheckoutView prepare(Long userId, Long preferredAddressId) {
        CartView cart = carts.view(CartRef.user(userId));
        List<AddressView> book = addresses.list(userId);
        Long selected = book.stream()
                .filter(a -> a.id().equals(preferredAddressId)).map(AddressView::id).findFirst()
                .or(() -> book.stream().filter(AddressView::isDefault).map(AddressView::id).findFirst())
                .orElse(book.isEmpty() ? null : book.getFirst().id());
        PricingService.Quote quote = pricing.quote(cart.lines().stream()
                .filter(CartView.Line::ok)
                .map(l -> new PricingService.PricedLine(l.variant().price(), l.quantity(), l.variant().shippingClass()))
                .toList());
        return new CheckoutView(cart, book, selected, quote, UUID.randomUUID());
    }

    /**
     * One transaction: idempotency check → fresh prices → reserve stock (all or nothing) → order + items + payment →
     * empty the bag. Returns the order number. A retried submit with the same token returns the existing order.
     */
    @Transactional
    public String placeOrder(Long userId, Long addressId, UUID checkoutToken) {
        Optional<Order> existing = orders.findByCheckoutToken(checkoutToken);
        if (existing.isPresent() && existing.get().belongsTo(userId)) {
            return existing.get().getOrderNumber();
        }
        AddressView address = addresses.getForUser(addressId, userId);
        List<StockLine> lines = StockLine.normalize(carts.checkoutLines(userId));
        if (lines.isEmpty()) {
            throw new DomainException("error.cart.empty");
        }
        Map<Long, VariantSnapshot> snaps = catalog.snapshots(lines.stream().map(StockLine::variantId).toList());
        for (StockLine line : lines) {
            VariantSnapshot v = snaps.get(line.variantId());
            if (v == null || !v.sellable()) {
                throw new DomainException("error.checkout.unavailable", v == null ? "#" + line.variantId()
                        : v.displayName());
            }
        }

        try {
            inventory.reserve(lines);
        } catch (OutOfStockException e) {
            VariantSnapshot v = snaps.get(e.getVariantId());
            throw new OutOfStockException(e.getVariantId(), e.getAvailable(), v == null ? "" : v.displayName());
        }

        List<OrderItem> items = lines.stream().map(line -> {
            VariantSnapshot v = snaps.get(line.variantId());
            return new OrderItem(v.variantId(), v.productSlug(), v.productName(), v.brandName(), v.sku(),
                    v.optionLabel(), v.price(), line.quantity());
        }).toList();
        PricingService.Quote quote = pricing.quote(lines.stream().map(line -> {
            VariantSnapshot v = snaps.get(line.variantId());
            return new PricingService.PricedLine(v.price(), line.quantity(), v.shippingClass());
        }).toList());

        Instant now = Instant.now(clock);
        Order order = Order.place(numbers.next(), userId, items, quote.shippingFee(), toSnapshot(address),
                checkoutToken, now, props.order().paymentWindow(), "customer:" + userId);
        orders.save(order);
        payments.save(Payment.pending(order, now));
        carts.clearForUser(userId);
        log.info("Order {} placed by user {} total {}", order.getOrderNumber(), userId, order.getTotal());
        return order.getOrderNumber();
    }

    /** Recovery path for the rare race where two identical submits hit the unique checkout_token constraint. */
    @Transactional(readOnly = true)
    public Optional<String> findByToken(Long userId, UUID token) {
        return orders.findByCheckoutToken(token).filter(o -> o.belongsTo(userId)).map(Order::getOrderNumber);
    }

    private static AddressSnapshot toSnapshot(AddressView a) {
        return new AddressSnapshot(a.recipientName(), a.phone(), a.line1(), a.subdistrict(), a.district(),
                a.province(), a.postalCode());
    }
}
