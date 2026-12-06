package com.skateshop.inventory.infra;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The only code allowed to change stock columns (ADR-003). Every statement is a single conditional UPDATE: the
 * WHERE clause re-checks the invariant under the row lock, so concurrent transactions can never oversell —
 * PostgreSQL re-evaluates the condition against the committed row after waiting for the lock.
 */
@Repository
public class StockRepository {

    private final JdbcClient jdbc;

    public StockRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return true if reserved; false when available stock is insufficient. */
    public boolean reserve(long variantId, int qty) {
        return jdbc.sql("""
                        UPDATE product_variants
                           SET stock_reserved = stock_reserved + :qty
                         WHERE id = :id AND active AND stock_on_hand - stock_reserved >= :qty
                        """)
                .param("id", variantId).param("qty", qty)
                .update() == 1;
    }

    /** Reservation → sale: physical stock leaves. Returns on-hand after, empty if no matching reservation. */
    public Optional<Integer> commit(long variantId, int qty) {
        return jdbc.sql("""
                        UPDATE product_variants
                           SET stock_on_hand = stock_on_hand - :qty, stock_reserved = stock_reserved - :qty
                         WHERE id = :id AND stock_reserved >= :qty
                        RETURNING stock_on_hand
                        """)
                .param("id", variantId).param("qty", qty)
                .query(Integer.class).optional();
    }

    public boolean release(long variantId, int qty) {
        return jdbc.sql("""
                        UPDATE product_variants SET stock_reserved = stock_reserved - :qty
                         WHERE id = :id AND stock_reserved >= :qty
                        """)
                .param("id", variantId).param("qty", qty)
                .update() == 1;
    }

    /** Adds physical stock (receive / return to stock). */
    public Optional<Integer> increase(long variantId, int qty) {
        return jdbc.sql("""
                        UPDATE product_variants SET stock_on_hand = stock_on_hand + :qty
                         WHERE id = :id
                        RETURNING stock_on_hand
                        """)
                .param("id", variantId).param("qty", qty)
                .query(Integer.class).optional();
    }

    /** Manual correction; refuses to go below what is already promised to customers. */
    public Optional<Integer> adjust(long variantId, int delta) {
        return jdbc.sql("""
                        UPDATE product_variants SET stock_on_hand = stock_on_hand + :delta
                         WHERE id = :id AND stock_on_hand + :delta >= stock_reserved AND stock_on_hand + :delta >= 0
                        RETURNING stock_on_hand
                        """)
                .param("id", variantId).param("delta", delta)
                .query(Integer.class).optional();
    }

    public void updateCost(long variantId, BigDecimal unitCost) {
        jdbc.sql("UPDATE product_variants SET cost_price = :cost WHERE id = :id")
                .param("id", variantId).param("cost", unitCost)
                .update();
    }

    public int available(long variantId) {
        return jdbc.sql("SELECT stock_on_hand - stock_reserved FROM product_variants WHERE id = :id")
                .param("id", variantId)
                .query(Integer.class).optional().orElse(0);
    }

    public boolean exists(long variantId) {
        return jdbc.sql("SELECT count(*) FROM product_variants WHERE id = :id")
                .param("id", variantId).query(Long.class).single() > 0;
    }
}
