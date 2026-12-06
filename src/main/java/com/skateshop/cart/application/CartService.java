package com.skateshop.cart.application;

import com.skateshop.cart.domain.Cart;
import com.skateshop.cart.domain.CartItem;
import com.skateshop.cart.infra.CartRepository;
import com.skateshop.catalog.application.CatalogLookupService;
import com.skateshop.catalog.application.VariantSnapshot;
import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.NotFoundException;
import com.skateshop.common.error.OutOfStockException;
import com.skateshop.common.money.Money;
import com.skateshop.inventory.domain.StockLine;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-04 Manage bag, plus merge on login (FR-CRT-04). */
@Service
public class CartService {

    private static final Logger log = LoggerFactory.getLogger(CartService.class);

    private final CartRepository carts;
    private final CatalogLookupService catalog;
    private final Clock clock;

    public CartService(CartRepository carts, CatalogLookupService catalog, Clock clock) {
        this.carts = carts;
        this.catalog = catalog;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CartView view(CartRef ref) {
        return find(ref).map(this::toView).orElse(CartView.empty());
    }

    @Transactional(readOnly = true)
    public int count(CartRef ref) {
        return find(ref).map(c -> c.getItems().stream().mapToInt(CartItem::getQuantity).sum()).orElse(0);
    }

    /**
     * Adds {@code qty} of a variant. Returns the guest token in use (new visitors get one created) so the web layer
     * can set the cookie.
     */
    @Transactional
    public UUID addItem(CartRef ref, long variantId, int qty) {
        if (qty < 1) {
            throw new DomainException("error.cart.qty");
        }
        VariantSnapshot v = snapshot(variantId);
        Cart cart = findOrCreate(ref);
        int target = cart.quantityOf(variantId) + qty;
        if (target > Cart.MAX_QTY_PER_LINE) {
            throw new DomainException("error.cart.maxQty", Cart.MAX_QTY_PER_LINE);
        }
        if (v.available() < target) {
            throw new OutOfStockException(variantId, v.available(), v.displayName());
        }
        cart.setQuantity(variantId, target, Instant.now(clock));
        carts.save(cart);
        return cart.getGuestToken();
    }

    @Transactional
    public void updateQuantity(CartRef ref, Long itemId, int qty) {
        Cart cart = find(ref).orElseThrow(() -> new NotFoundException("cart"));
        CartItem item = cart.findItem(itemId).orElseThrow(() -> new NotFoundException("cart item"));
        if (qty <= 0) {
            cart.remove(itemId, Instant.now(clock));
            return;
        }
        if (qty > Cart.MAX_QTY_PER_LINE) {
            throw new DomainException("error.cart.maxQty", Cart.MAX_QTY_PER_LINE);
        }
        VariantSnapshot v = snapshot(item.getVariantId());
        if (qty > item.getQuantity() && v.available() < qty) {
            throw new OutOfStockException(v.variantId(), v.available(), v.displayName());
        }
        cart.setQuantity(item.getVariantId(), qty, Instant.now(clock));
    }

    @Transactional
    public void removeItem(CartRef ref, Long itemId) {
        find(ref).ifPresent(cart -> cart.remove(itemId, Instant.now(clock)));
    }

    /**
     * FR-CRT-04: moves the guest bag into the user's bag. Quantities are summed and capped by availability and the
     * per-line limit. Returns true when something had to be capped (so the UI can tell the customer).
     */
    @Transactional
    public boolean mergeGuestCart(UUID guestToken, Long userId) {
        if (guestToken == null) {
            return false;
        }
        Optional<Cart> guest = carts.findByGuestToken(guestToken);
        if (guest.isEmpty() || guest.get().isEmpty()) {
            guest.ifPresent(carts::delete);
            return false;
        }
        Cart userCart = carts.findByUserId(userId).orElseGet(() -> carts.save(Cart.forUser(userId, now())));
        Map<Long, VariantSnapshot> snaps = catalog.snapshots(
                guest.get().getItems().stream().map(CartItem::getVariantId).toList());
        boolean capped = false;
        for (CartItem item : guest.get().getItems()) {
            VariantSnapshot v = snaps.get(item.getVariantId());
            if (v == null || !v.sellable() || v.available() <= 0) {
                capped = true;
                continue;
            }
            int wanted = userCart.quantityOf(item.getVariantId()) + item.getQuantity();
            int allowed = Math.min(wanted, Math.min(v.available(), Cart.MAX_QTY_PER_LINE));
            capped |= allowed < wanted;
            if (allowed > 0) {
                userCart.setQuantity(item.getVariantId(), allowed, now());
            }
        }
        carts.delete(guest.get());
        log.debug("Merged guest cart {} into user {}", guestToken, userId);
        return capped;
    }

    /** Lines for checkout; ordering re-validates price and stock itself. */
    @Transactional(readOnly = true)
    public List<StockLine> checkoutLines(Long userId) {
        return carts.findByUserId(userId)
                .map(c -> c.getItems().stream().map(i -> new StockLine(i.getVariantId(), i.getQuantity())).toList())
                .orElse(List.of());
    }

    @Transactional
    public void clearForUser(Long userId) {
        carts.findByUserId(userId).ifPresent(c -> c.clear(now()));
    }

    /** Puts items back into a user's bag, e.g. "order again" after an order expired. */
    @Transactional
    public void restoreItems(Long userId, List<StockLine> lines) {
        Cart cart = carts.findByUserId(userId).orElseGet(() -> carts.save(Cart.forUser(userId, now())));
        for (StockLine line : lines) {
            int qty = Math.min(cart.quantityOf(line.variantId()) + line.quantity(), Cart.MAX_QTY_PER_LINE);
            cart.setQuantity(line.variantId(), qty, now());
        }
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Bangkok")
    @Transactional
    public void purgeStaleGuestCarts() {
        int n = carts.deleteStaleGuestCarts(now().minus(Duration.ofDays(30)));
        if (n > 0) {
            log.info("Purged {} stale guest carts", n);
        }
    }

    private CartView toView(Cart cart) {
        if (cart.isEmpty()) {
            return CartView.empty();
        }
        Map<Long, VariantSnapshot> snaps = catalog.snapshots(
                cart.getItems().stream().map(CartItem::getVariantId).toList());
        List<CartView.Line> lines = new ArrayList<>();
        Money subtotal = Money.ZERO;
        int count = 0;
        boolean issues = false;
        for (CartItem item : cart.getItems()) {
            VariantSnapshot v = snaps.get(item.getVariantId());
            if (v == null) {
                continue;
            }
            CartView.Issue issue = !v.sellable() ? CartView.Issue.UNAVAILABLE
                    : v.available() <= 0 ? CartView.Issue.SOLD_OUT
                    : v.available() < item.getQuantity() ? CartView.Issue.INSUFFICIENT
                    : CartView.Issue.NONE;
            int max = Math.max(0, Math.min(v.available(), Cart.MAX_QTY_PER_LINE));
            lines.add(new CartView.Line(item.getId(), v, item.getQuantity(), issue, max));
            if (issue == CartView.Issue.NONE) {
                subtotal = subtotal.plus(v.price().times(item.getQuantity()));
            } else {
                issues = true;
            }
            count += item.getQuantity();
        }
        return new CartView(List.copyOf(lines), subtotal, count, issues);
    }

    private VariantSnapshot snapshot(long variantId) {
        VariantSnapshot v = catalog.snapshots(List.of(variantId)).get(variantId);
        if (v == null || !v.sellable()) {
            throw new NotFoundException("variant");
        }
        return v;
    }

    private Optional<Cart> find(CartRef ref) {
        if (ref.isUser()) {
            return carts.findByUserId(ref.userId());
        }
        return ref.guestToken() == null ? Optional.empty() : carts.findByGuestToken(ref.guestToken());
    }

    private Cart findOrCreate(CartRef ref) {
        return find(ref).orElseGet(() -> carts.save(ref.isUser() ? Cart.forUser(ref.userId(), now())
                : Cart.forGuest(ref.guestToken() != null ? ref.guestToken() : UUID.randomUUID(), now())));
    }

    private Instant now() {
        return Instant.now(clock);
    }
}
