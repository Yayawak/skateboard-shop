package com.skateshop.ordering.application;

import com.skateshop.catalog.application.PageResult;
import com.skateshop.common.money.Money;
import com.skateshop.common.time.ThaiTime;
import com.skateshop.inventory.application.InventoryService;
import com.skateshop.inventory.application.StockRow;
import com.skateshop.ordering.domain.OrderStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-27 / FR-ADM-01: what the shop owner must do today. */
@Service
public class DashboardService {

    private final OrderQueryService orders;
    private final InventoryService inventory;
    private final Clock clock;

    public DashboardService(OrderQueryService orders, InventoryService inventory, Clock clock) {
        this.orders = orders;
        this.inventory = inventory;
        this.clock = clock;
    }

    public record Dashboard(Map<OrderStatus, Long> counts, Money salesToday, long ordersToday, Money salesMonth,
                            long ordersMonth, List<OrderSummaryView> toReview, List<OrderSummaryView> toPack,
                            List<OrderSummaryView> toShip, List<StockRow> lowStock) {}

    @Transactional(readOnly = true)
    public Dashboard load() {
        LocalDate today = LocalDate.now(clock.withZone(ThaiTime.ZONE));
        Instant startOfDay = today.atStartOfDay(ThaiTime.ZONE).toInstant();
        Instant startOfMonth = today.withDayOfMonth(1).atStartOfDay(ThaiTime.ZONE).toInstant();
        return new Dashboard(
                orders.countsByStatus(),
                orders.salesSince(startOfDay), orders.ordersSince(startOfDay),
                orders.salesSince(startOfMonth), orders.ordersSince(startOfMonth),
                top(orders.listForAdmin(OrderStatus.PAYMENT_REVIEW.name(), null, 0)),
                top(orders.listForAdmin(OrderStatus.PAID.name(), null, 0)),
                top(orders.listForAdmin(OrderStatus.PROCESSING.name(), null, 0)),
                inventory.lowStock(8));
    }

    private static List<OrderSummaryView> top(PageResult<OrderSummaryView> page) {
        return page.items().stream().limit(6).toList();
    }
}
