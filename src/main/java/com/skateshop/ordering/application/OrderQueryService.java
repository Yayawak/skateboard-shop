package com.skateshop.ordering.application;

import com.skateshop.catalog.application.PageResult;
import com.skateshop.catalog.application.ProductArt;
import com.skateshop.common.error.NotFoundException;
import com.skateshop.common.money.Money;
import com.skateshop.ordering.domain.Order;
import com.skateshop.ordering.domain.OrderStatus;
import com.skateshop.ordering.domain.Payment;
import com.skateshop.ordering.infra.OrderRepository;
import com.skateshop.ordering.infra.PaymentRepository;
import com.skateshop.ordering.infra.ShipmentRepository;
import com.skateshop.storage.application.FileTypeSniffer;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read side for orders. Customer lookups are owner-scoped and answer 404 otherwise (T-09). */
@Service
@Transactional(readOnly = true)
public class OrderQueryService {

    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final ShipmentRepository shipments;
    private final JdbcClient jdbc;

    public OrderQueryService(OrderRepository orders, PaymentRepository payments, ShipmentRepository shipments,
                             JdbcClient jdbc) {
        this.orders = orders;
        this.payments = payments;
        this.shipments = shipments;
        this.jdbc = jdbc;
    }

    public OrderDetailView getForCustomer(String orderNumber, Long userId) {
        return toDetail(orders.findByOrderNumberAndUserId(orderNumber, userId)
                .orElseThrow(() -> new NotFoundException("order")));
    }

    public OrderDetailView getForAdmin(String orderNumber) {
        return toDetail(orders.findByOrderNumber(orderNumber).orElseThrow(() -> new NotFoundException("order")));
    }

    public PageResult<OrderSummaryView> listForCustomer(Long userId, String group, int page) {
        List<String> statuses = switch (group == null ? "" : group) {
            case "active" -> List.of("PENDING_PAYMENT", "PAYMENT_REVIEW", "PAID", "PROCESSING", "SHIPPED");
            case "done" -> List.of("COMPLETED");
            case "cancelled" -> List.of("CANCELLED", "EXPIRED");
            default -> List.of();
        };
        return summaries(userId, statuses, null, page, 10);
    }

    public PageResult<OrderSummaryView> listForAdmin(String status, String q, int page) {
        List<String> statuses = status == null || status.isBlank() ? List.of() : List.of(status);
        return summaries(null, statuses, q, page, 25);
    }

    /** Most recent unpaid order, for the storefront reminder banner. */
    public Optional<OrderSummaryView> pendingPaymentFor(Long userId) {
        return orders.findPendingPayment(userId, PageRequest.of(0, 1)).stream().findFirst()
                .map(o -> new OrderSummaryView(o.getOrderNumber(), o.getStatus(), o.getTotal(), 0, o.getPlacedAt(),
                        o.getPaymentDueAt(), null, null, null, false, List.of()));
    }

    public Map<OrderStatus, Long> countsByStatus() {
        Map<OrderStatus, Long> counts = new EnumMap<>(OrderStatus.class);
        for (OrderStatus s : OrderStatus.values()) {
            counts.put(s, 0L);
        }
        jdbc.sql("SELECT status, count(*) FROM orders GROUP BY status")
                .query(rs -> {
                    counts.put(OrderStatus.valueOf(rs.getString(1)), rs.getLong(2));
                });
        return counts;
    }

    /** Revenue of verified orders placed since {@code from}. */
    public Money salesSince(Instant from) {
        return Money.of(jdbc.sql("""
                        SELECT COALESCE(SUM(total_amount), 0) FROM orders
                         WHERE placed_at >= :from AND status IN ('PAID','PROCESSING','SHIPPED','COMPLETED')
                        """)
                .param("from", Timestamp.from(from))
                .query(java.math.BigDecimal.class).single());
    }

    public long ordersSince(Instant from) {
        return jdbc.sql("""
                        SELECT count(*) FROM orders
                         WHERE placed_at >= :from AND status IN ('PAID','PROCESSING','SHIPPED','COMPLETED')
                        """)
                .param("from", Timestamp.from(from))
                .query(Long.class).single();
    }

    private PageResult<OrderSummaryView> summaries(Long userId, List<String> statuses, String q, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE TRUE ");
        Map<String, Object> params = new HashMap<>();
        if (userId != null) {
            where.append(" AND o.user_id = :userId ");
            params.put("userId", userId);
        }
        if (!statuses.isEmpty()) {
            where.append(" AND o.status IN (:statuses) ");
            params.put("statuses", statuses);
        }
        if (q != null && !q.isBlank()) {
            where.append(" AND (o.order_number ILIKE :q OR u.email ILIKE :q OR u.full_name ILIKE :q"
                    + " OR o.ship_phone ILIKE :q OR o.ship_recipient_name ILIKE :q) ");
            params.put("q", "%" + q.trim() + "%");
        }
        long total = jdbc.sql("SELECT count(*) FROM orders o JOIN users u ON u.id = o.user_id" + where)
                .params(params).query(Long.class).single();
        params.put("limit", size);
        params.put("offset", (long) page * size);
        List<OrderSummaryView> rows = jdbc.sql("""
                        SELECT o.order_number, o.status, o.total_amount, o.placed_at, o.payment_due_at,
                               u.full_name, u.email, o.ship_phone,
                               (SELECT COALESCE(SUM(quantity), 0) FROM order_items i WHERE i.order_id = o.id) AS qty,
                               EXISTS (SELECT 1 FROM payments p WHERE p.order_id = o.id AND p.status = 'PROOF_SUBMITTED'
                                        AND p.amount_declared IS NOT NULL AND p.amount_declared <> p.amount_due) AS mismatch,
                               (SELECT string_agg(concat_ws('~', c.slug, coalesce(pc.slug, ''), p.id::text,
                                                  coalesce((SELECT im.storage_key FROM product_images im
                                                             WHERE im.product_id = p.id ORDER BY im.sort_order, im.id
                                                             LIMIT 1), '')), '|')
                                  FROM (SELECT variant_id FROM order_items WHERE order_id = o.id ORDER BY id LIMIT 4) oi
                                  JOIN product_variants v ON v.id = oi.variant_id
                                  JOIN products p ON p.id = v.product_id
                                  JOIN categories c ON c.id = p.category_id
                                  LEFT JOIN categories pc ON pc.id = c.parent_id) AS thumbs
                        FROM orders o JOIN users u ON u.id = o.user_id
                        """ + where + " ORDER BY o.placed_at DESC LIMIT :limit OFFSET :offset")
                .params(params)
                .query((rs, i) -> {
                    Timestamp due = rs.getTimestamp("payment_due_at");
                    return new OrderSummaryView(rs.getString("order_number"),
                            OrderStatus.valueOf(rs.getString("status")), Money.of(rs.getBigDecimal("total_amount")),
                            rs.getInt("qty"), rs.getTimestamp("placed_at").toInstant(),
                            due == null ? null : due.toInstant(), rs.getString("full_name"), rs.getString("email"),
                            rs.getString("ship_phone"), rs.getBoolean("mismatch"), parseThumbs(rs.getString("thumbs")));
                })
                .list();
        return new PageResult<>(rows, page, size, total);
    }

    private static List<OrderSummaryView.Thumb> parseThumbs(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<OrderSummaryView.Thumb> thumbs = new ArrayList<>();
        for (String part : raw.split("\\|")) {
            String[] f = Arrays.copyOf(part.split("~", -1), 4);
            long productId = f[2] == null || f[2].isBlank() ? 0 : Long.parseLong(f[2]);
            thumbs.add(new OrderSummaryView.Thumb(ProductArt.kind(f[0], f[1]), ProductArt.hue(productId),
                    f[3] == null || f[3].isBlank() ? null : f[3]));
        }
        return thumbs;
    }

    private OrderDetailView toDetail(Order o) {
        record UserRow(String name, String email) {}
        UserRow user = jdbc.sql("SELECT full_name, email FROM users WHERE id = :id").param("id", o.getUserId())
                .query((rs, i) -> new UserRow(rs.getString(1), rs.getString(2))).single();
        Map<Long, String[]> artByVariant = new HashMap<>();
        jdbc.sql("""
                        SELECT v.id, c.slug, coalesce(pc.slug, ''), p.id FROM product_variants v
                        JOIN products p ON p.id = v.product_id JOIN categories c ON c.id = p.category_id
                        LEFT JOIN categories pc ON pc.id = c.parent_id WHERE v.id IN (:ids)
                        """)
                .param("ids", o.getItems().stream().map(i -> i.getVariantId()).toList())
                .query(rs -> {
                    artByVariant.put(rs.getLong(1), new String[] {rs.getString(2), rs.getString(3), rs.getString(4)});
                });
        List<OrderDetailView.Item> items = o.getItems().stream().map(i -> {
            String[] art = artByVariant.getOrDefault(i.getVariantId(), new String[] {"", "", "0"});
            return new OrderDetailView.Item(i.getVariantId(), i.getProductSlug(), i.getProductName(), i.getBrand(),
                    i.getSku(), i.getOption(), i.getUnitPrice(), i.getQuantity(), i.getLineTotal(),
                    ProductArt.kind(art[0], art[1]), ProductArt.hue(Long.parseLong(art[2])));
        }).toList();
        List<OrderDetailView.HistoryEntry> history = o.getHistory().stream()
                .map(h -> new OrderDetailView.HistoryEntry(h.getFromStatus(), h.getToStatus(), h.getActor(),
                        h.getNote(), h.getCreatedAt()))
                .toList();
        List<OrderDetailView.PaymentInfo> attempts = payments.findByOrderIdOrderByIdDesc(o.getId()).stream()
                .map(OrderQueryService::toPaymentInfo).toList();
        OrderDetailView.PaymentInfo current = attempts.stream()
                .filter(p -> p.status() != com.skateshop.ordering.domain.PaymentStatus.REJECTED)
                .findFirst().orElse(attempts.isEmpty() ? null : attempts.getFirst());
        OrderDetailView.ShipmentInfo shipment = shipments.findByOrderId(o.getId())
                .map(s -> new OrderDetailView.ShipmentInfo(s.getId(), s.getCarrier(), s.getTrackingNumber(),
                        s.trackingUrl(), s.getStatus().name(), s.getShippedOn(), s.getDeliveredAt(), s.getVersion()))
                .orElse(null);
        return new OrderDetailView(o.getId(), o.getOrderNumber(), o.getUserId(), user.name(), user.email(),
                o.getStatus(), o.getSubtotal(), o.getShippingFee(), o.getTotal(), o.getShippingAddress(),
                o.getPlacedAt(), o.getPaymentDueAt(), o.getVersion(), items, history, current, attempts, shipment);
    }

    private static OrderDetailView.PaymentInfo toPaymentInfo(Payment p) {
        return new OrderDetailView.PaymentInfo(p.getId(), p.getStatus(), p.getAmountDue(), p.getAmountDeclared(),
                p.getTransferredAt(), p.getProofKey() != null,
                p.getProofKey() == null ? null : FileTypeSniffer.contentTypeForKey(p.getProofKey()),
                p.getRejectReason(), p.getVerifiedAt(), p.getCreatedAt());
    }
}
