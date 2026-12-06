package com.skateshop.ordering.application;

import com.skateshop.cart.application.CartService;
import com.skateshop.common.error.DomainException;
import com.skateshop.inventory.application.InventoryService;
import com.skateshop.ordering.domain.Order;
import com.skateshop.ordering.domain.OrderStatus;
import com.skateshop.ordering.infra.OrderRepository;
import com.skateshop.common.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-11 cancel unpaid order, plus "สั่งอีกครั้ง". */
@Service
public class CustomerOrderService {

    private final OrderSupport support;
    private final OrderRepository orders;
    private final InventoryService inventory;
    private final CartService carts;
    private final Clock clock;

    public CustomerOrderService(OrderSupport support, OrderRepository orders, InventoryService inventory,
                                CartService carts, Clock clock) {
        this.support = support;
        this.orders = orders;
        this.inventory = inventory;
        this.carts = carts;
        this.clock = clock;
    }

    @Transactional
    public void cancel(Long userId, String orderNumber) {
        Order order = support.lockForCustomer(orderNumber, userId);
        if (!order.getStatus().isCustomerCancellable()) {
            throw new DomainException("error.order.notCancellable");
        }
        OrderStatus previous = order.cancel(Instant.now(clock), "customer:" + userId, "ลูกค้ายกเลิก");
        support.livePayment(order).ifPresent(p -> p.cancelIfOpen());
        if (!previous.isStockCommitted()) {
            inventory.release(OrderSupport.stockLines(order), orderNumber);
        }
    }

    /** Puts the items of any past order back in the bag (availability is re-checked at checkout). */
    @Transactional
    public void reorder(Long userId, String orderNumber) {
        Order order = orders.findByOrderNumberAndUserId(orderNumber, userId)
                .orElseThrow(() -> new NotFoundException("order"));
        carts.restoreItems(userId, OrderSupport.stockLines(order));
    }
}
