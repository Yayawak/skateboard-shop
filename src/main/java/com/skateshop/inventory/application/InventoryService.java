package com.skateshop.inventory.application;

import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.NotFoundException;
import com.skateshop.common.error.OutOfStockException;
import com.skateshop.common.money.Money;
import com.skateshop.inventory.domain.InventoryMovement;
import com.skateshop.inventory.domain.MovementType;
import com.skateshop.inventory.domain.StockLine;
import com.skateshop.inventory.infra.InventoryMovementRepository;
import com.skateshop.inventory.infra.StockRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stock lifecycle (ADR-003): reserve at checkout → commit when payment is verified → release on cancel/expiry
 * before payment → restock on cancel after payment. Lifecycle methods require the caller's transaction so a failure
 * rolls back the whole order operation.
 */
@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final StockRepository stock;
    private final InventoryMovementRepository movements;
    private final JdbcClient jdbc;
    private final Clock clock;

    public InventoryService(StockRepository stock, InventoryMovementRepository movements, JdbcClient jdbc,
                            Clock clock) {
        this.stock = stock;
        this.movements = movements;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** All-or-nothing: throws {@link OutOfStockException} on the first line that cannot be reserved. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reserve(Collection<StockLine> lines) {
        for (StockLine line : StockLine.normalize(lines)) {
            if (!stock.reserve(line.variantId(), line.quantity())) {
                throw new OutOfStockException(line.variantId(), stock.available(line.variantId()));
            }
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void commit(Collection<StockLine> lines, String reference, Long actorId) {
        Instant now = Instant.now(clock);
        for (StockLine line : StockLine.normalize(lines)) {
            int after = stock.commit(line.variantId(), line.quantity())
                    .orElseThrow(() -> new IllegalStateException(
                            "No reservation to commit for variant " + line.variantId() + " (" + reference + ")"));
            movements.save(new InventoryMovement(line.variantId(), MovementType.SALE, -line.quantity(), after,
                    null, reference, actorId, now));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void release(Collection<StockLine> lines, String reference) {
        for (StockLine line : StockLine.normalize(lines)) {
            if (!stock.release(line.variantId(), line.quantity())) {
                log.error("Release found no reservation: variant={} qty={} ref={}", line.variantId(),
                        line.quantity(), reference);
            }
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void restock(Collection<StockLine> lines, String reference, Long actorId) {
        Instant now = Instant.now(clock);
        for (StockLine line : StockLine.normalize(lines)) {
            int after = stock.increase(line.variantId(), line.quantity())
                    .orElseThrow(() -> new NotFoundException("variant"));
            movements.save(new InventoryMovement(line.variantId(), MovementType.RETURN_TO_STOCK, line.quantity(),
                    after, null, reference, actorId, now));
        }
    }

    /** FR-INV-01 */
    @Transactional
    public int receive(long variantId, int quantity, BigDecimal unitCost, String note, Long actorId) {
        if (quantity <= 0) {
            throw new DomainException("error.stock.receivePositive");
        }
        int after = stock.increase(variantId, quantity).orElseThrow(() -> new NotFoundException("variant"));
        if (unitCost != null && unitCost.signum() > 0) {
            stock.updateCost(variantId, unitCost);
        }
        movements.save(new InventoryMovement(variantId, MovementType.RECEIVE, quantity, after, Money.of(unitCost),
                blankToNull(note), actorId, Instant.now(clock)));
        return after;
    }

    /** FR-INV-02 */
    @Transactional
    public int adjust(long variantId, int delta, String reason, Long actorId) {
        if (delta == 0) {
            throw new DomainException("error.stock.adjustZero");
        }
        if (reason == null || reason.isBlank()) {
            throw new DomainException("error.stock.reasonRequired");
        }
        if (!stock.exists(variantId)) {
            throw new NotFoundException("variant");
        }
        int after = stock.adjust(variantId, delta)
                .orElseThrow(() -> new DomainException("error.stock.adjustBelowReserved"));
        movements.save(new InventoryMovement(variantId, MovementType.ADJUST, delta, after, null, reason.trim(),
                actorId, Instant.now(clock)));
        return after;
    }

    @Transactional(readOnly = true)
    public int available(long variantId) {
        return stock.available(variantId);
    }

    @Transactional(readOnly = true)
    public List<StockRow> overview(String q, boolean lowOnly) {
        return query(q, lowOnly, null);
    }

    private List<StockRow> query(String q, boolean lowOnly, Long variantId) {
        String like = q == null || q.isBlank() ? null : "%" + q.trim() + "%";
        StringBuilder sql = new StringBuilder("""
                SELECT v.id, p.id AS product_id, p.name, b.name AS brand, v.sku, v.option_value, v.stock_on_hand,
                       v.stock_reserved, v.low_stock_threshold, v.cost_price, v.price, (v.active AND p.active) AS active
                FROM product_variants v JOIN products p ON p.id = v.product_id JOIN brands b ON b.id = p.brand_id
                WHERE TRUE
                """);
        if (like != null) {
            sql.append(" AND (p.name ILIKE :like OR v.sku ILIKE :like OR b.name ILIKE :like) ");
        }
        if (variantId != null) {
            sql.append(" AND v.id = :vid ");
        }
        if (lowOnly) {
            sql.append(" AND v.active AND p.active AND v.stock_on_hand - v.stock_reserved <= v.low_stock_threshold ");
        }
        sql.append(" ORDER BY (v.stock_on_hand - v.stock_reserved) ASC, p.name, v.sort_order LIMIT 300");
        var spec = jdbc.sql(sql.toString());
        if (like != null) {
            spec = spec.param("like", like);
        }
        if (variantId != null) {
            spec = spec.param("vid", variantId);
        }
        return spec.query((rs, i) -> new StockRow(rs.getLong("id"), rs.getLong("product_id"), rs.getString("name"),
                rs.getString("brand"), rs.getString("sku"), rs.getString("option_value"), rs.getInt("stock_on_hand"),
                rs.getInt("stock_reserved"), rs.getInt("low_stock_threshold"),
                Money.of(rs.getBigDecimal("cost_price")), Money.of(rs.getBigDecimal("price")),
                rs.getBoolean("active"))).list();
    }

    @Transactional(readOnly = true)
    public List<StockRow> lowStock(int limit) {
        return overview(null, true).stream().limit(limit).toList();
    }

    @Transactional(readOnly = true)
    public StockRow row(long variantId) {
        return query(null, false, variantId).stream().findFirst()
                .orElseThrow(() -> new NotFoundException("variant"));
    }

    @Transactional(readOnly = true)
    public List<MovementView> movements(long variantId) {
        return movements.findTop50ByVariantIdOrderByCreatedAtDescIdDesc(variantId).stream()
                .map(MovementView::of).toList();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
