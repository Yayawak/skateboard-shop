package com.skateshop.ordering.application;

import com.skateshop.inventory.application.InventoryService;
import com.skateshop.ordering.domain.Order;
import com.skateshop.ordering.infra.OrderRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * UC-30: unpaid orders past their window become EXPIRED and give their reserved stock back. Batches of 100 rows
 * locked with SKIP LOCKED, so several app instances can run this without double-processing.
 */
@Service
public class OrderExpiryService {

    private static final Logger log = LoggerFactory.getLogger(OrderExpiryService.class);
    private static final int BATCH = 100;

    private final OrderRepository orders;
    private final OrderSupport support;
    private final InventoryService inventory;
    private final TransactionTemplate tx;
    private final Clock clock;

    public OrderExpiryService(OrderRepository orders, OrderSupport support, InventoryService inventory,
                              TransactionTemplate tx, Clock clock) {
        this.orders = orders;
        this.support = support;
        this.inventory = inventory;
        this.tx = tx;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${shop.order.expiry-check:PT5M}", initialDelayString = "PT1M")
    public void scheduled() {
        int n = expireOverdue();
        if (n > 0) {
            log.info("Expired {} unpaid orders", n);
        }
    }

    /** @return number of orders expired */
    public int expireOverdue() {
        int total = 0;
        while (true) {
            Integer done = tx.execute(status -> {
                Instant now = Instant.now(clock);
                List<Long> ids = orders.lockOverdueIds(now, BATCH);
                for (Long id : ids) {
                    Order order = orders.findById(id).orElseThrow();
                    order.expire(now);
                    support.livePayment(order).ifPresent(p -> p.cancelIfOpen());
                    inventory.release(OrderSupport.stockLines(order), order.getOrderNumber());
                }
                return ids.size();
            });
            total += done == null ? 0 : done;
            if (done == null || done < BATCH) {
                return total;
            }
        }
    }
}
