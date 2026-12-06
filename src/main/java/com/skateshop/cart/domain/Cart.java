package com.skateshop.cart.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Server-side bag (ADR-004). Belongs to a user or to a guest cookie token. Never reserves stock. */
@Entity
@Table(name = "carts")
public class Cart {

    public static final int MAX_QTY_PER_LINE = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "guest_token")
    private UUID guestToken;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("addedAt ASC, id ASC")
    private List<CartItem> items = new ArrayList<>();

    protected Cart() {}

    public static Cart forUser(Long userId, Instant now) {
        Cart cart = new Cart();
        cart.userId = userId;
        cart.updatedAt = now;
        return cart;
    }

    public static Cart forGuest(UUID token, Instant now) {
        Cart cart = new Cart();
        cart.guestToken = token;
        cart.updatedAt = now;
        return cart;
    }

    /** Sets the line to {@code quantity} (adds the line if missing). Caller validates stock. */
    public CartItem setQuantity(long variantId, int quantity, Instant now) {
        if (quantity < 1 || quantity > MAX_QTY_PER_LINE) {
            throw new IllegalArgumentException("quantity out of range");
        }
        CartItem item = find(variantId).orElseGet(() -> {
            CartItem created = new CartItem(this, variantId, now);
            items.add(created);
            return created;
        });
        item.setQuantity(quantity);
        updatedAt = now;
        return item;
    }

    public int quantityOf(long variantId) {
        return find(variantId).map(CartItem::getQuantity).orElse(0);
    }

    public Optional<CartItem> find(long variantId) {
        return items.stream().filter(i -> i.getVariantId() == variantId).findFirst();
    }

    public Optional<CartItem> findItem(Long itemId) {
        return items.stream().filter(i -> i.getId().equals(itemId)).findFirst();
    }

    public void remove(Long itemId, Instant now) {
        items.removeIf(i -> i.getId().equals(itemId));
        updatedAt = now;
    }

    public void removeVariant(long variantId) {
        items.removeIf(i -> i.getVariantId() == variantId);
    }

    public void clear(Instant now) {
        items.clear();
        updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public UUID getGuestToken() {
        return guestToken;
    }

    public List<CartItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }
}
