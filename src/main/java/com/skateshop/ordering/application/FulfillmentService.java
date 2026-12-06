package com.skateshop.ordering.application;

import com.skateshop.common.error.DomainException;
import com.skateshop.inventory.application.InventoryService;
import com.skateshop.ordering.domain.Carrier;
import com.skateshop.ordering.domain.Order;
import com.skateshop.ordering.domain.OrderStatus;
import com.skateshop.ordering.domain.Shipment;
import com.skateshop.ordering.infra.ShipmentRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin-side lifecycle after payment: pack (UC-23), ship (UC-24), complete (UC-25), cancel (UC-26). */
@Service
public class FulfillmentService {

    private static final Logger log = LoggerFactory.getLogger(FulfillmentService.class);

    private final OrderSupport support;
    private final ShipmentRepository shipments;
    private final InventoryService inventory;
    private final Clock clock;

    public FulfillmentService(OrderSupport support, ShipmentRepository shipments, InventoryService inventory,
                              Clock clock) {
        this.support = support;
        this.shipments = shipments;
        this.inventory = inventory;
        this.clock = clock;
    }

    @Transactional
    public void startProcessing(Long adminId, String orderNumber, Long expectedVersion) {
        support.lockForAdmin(orderNumber, expectedVersion).startProcessing(Instant.now(clock), "admin:" + adminId);
    }

    /** Validates the tracking number before touching the order, so a typo never marks it shipped (T-08). */
    @Transactional
    public void ship(Long adminId, String orderNumber, Long expectedVersion, Carrier carrier, String trackingNumber,
                     LocalDate shippedOn) {
        Order order = support.lockForAdmin(orderNumber, expectedVersion);
        if (shipments.findByOrderId(order.getId()).isPresent()) {
            throw new DomainException("error.shipment.exists");
        }
        Shipment shipment = Shipment.ship(order, carrier, trackingNumber,
                shippedOn == null ? LocalDate.now(clock) : shippedOn);
        order.markShipped(Instant.now(clock), "admin:" + adminId,
                carrier.getDisplayName() + " " + shipment.getTrackingNumber());
        shipments.save(shipment);
        log.info("Order {} shipped via {} {}", orderNumber, carrier, shipment.getTrackingNumber());
    }

    /** FR-SHP-04: fix a mistyped tracking number; logged as a note on the order. */
    @Transactional
    public void correctTracking(Long adminId, String orderNumber, Carrier carrier, String trackingNumber) {
        Order order = support.lockForAdmin(orderNumber, null);
        Shipment shipment = shipments.findByOrderId(order.getId())
                .orElseThrow(() -> new DomainException("error.shipment.missing"));
        String before = shipment.getCarrier().getDisplayName() + " " + shipment.getTrackingNumber();
        shipment.correctTracking(carrier, trackingNumber);
        order.addNote("แก้ไขเลขพัสดุ: " + before + " → " + carrier.getDisplayName() + " "
                + shipment.getTrackingNumber(), Instant.now(clock), "admin:" + adminId);
    }

    @Transactional
    public void complete(Long adminId, String orderNumber, Long expectedVersion) {
        Order order = support.lockForAdmin(orderNumber, expectedVersion);
        Instant now = Instant.now(clock);
        order.complete(now, "admin:" + adminId);
        shipments.findByOrderId(order.getId()).ifPresent(s -> s.markDelivered(now));
    }

    /**
     * UC-26 / BR-07. Before payment → release reservation. After payment → physical restock + movement; the refund
     * itself happens outside the system and the reason is recorded.
     */
    @Transactional
    public void cancel(Long adminId, String orderNumber, Long expectedVersion, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new DomainException("error.order.cancelReason");
        }
        Order order = support.lockForAdmin(orderNumber, expectedVersion);
        OrderStatus previous = order.cancel(Instant.now(clock), "admin:" + adminId, reason.trim());
        support.livePayment(order).ifPresent(p -> p.cancelIfOpen());
        if (previous.isStockCommitted()) {
            inventory.restock(OrderSupport.stockLines(order), orderNumber, adminId);
        } else {
            inventory.release(OrderSupport.stockLines(order), orderNumber);
        }
        log.info("Order {} cancelled by admin {} (was {})", orderNumber, adminId, previous);
    }
}
