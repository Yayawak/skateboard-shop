package com.skateshop.cart.infra;

import com.skateshop.cart.domain.Cart;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CartRepository extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUserId(Long userId);

    Optional<Cart> findByGuestToken(UUID guestToken);

    @Modifying
    @Query("delete from Cart c where c.userId is null and c.updatedAt < :before")
    int deleteStaleGuestCarts(Instant before);
}
