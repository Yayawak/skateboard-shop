package com.skateshop.ordering.domain;

import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.IllegalStateTransitionException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;

/** Created only when the parcel is actually handed to the carrier (docs/04 §3). */
@Entity
@Table(name = "shipments")
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Carrier carrier;

    @Column(name = "tracking_number", nullable = false)
    private String trackingNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ShipmentStatus status;

    @Column(name = "shipped_on", nullable = false)
    private LocalDate shippedOn;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Version
    private long version;

    protected Shipment() {}

    /** Validates before anything changes, so a typo never moves the order to SHIPPED (T-08). */
    public static Shipment ship(Order order, Carrier carrier, String trackingNumber, LocalDate shippedOn) {
        validate(carrier, trackingNumber);
        Shipment s = new Shipment();
        s.order = order;
        s.carrier = carrier;
        s.trackingNumber = Carrier.normalize(trackingNumber);
        s.shippedOn = shippedOn;
        s.status = ShipmentStatus.SHIPPED;
        return s;
    }

    public void correctTracking(Carrier carrier, String trackingNumber) {
        validate(carrier, trackingNumber);
        this.carrier = carrier;
        this.trackingNumber = Carrier.normalize(trackingNumber);
    }

    public void markDelivered(Instant now) {
        if (status != ShipmentStatus.SHIPPED) {
            throw new IllegalStateTransitionException(status, ShipmentStatus.DELIVERED);
        }
        status = ShipmentStatus.DELIVERED;
        deliveredAt = now;
    }

    public void markReturned() {
        if (status != ShipmentStatus.SHIPPED) {
            throw new IllegalStateTransitionException(status, ShipmentStatus.RETURNED);
        }
        status = ShipmentStatus.RETURNED;
    }

    public String trackingUrl() {
        return carrier.trackingUrl(trackingNumber);
    }

    private static void validate(Carrier carrier, String trackingNumber) {
        if (carrier == null) {
            throw new DomainException("error.shipment.carrierRequired");
        }
        if (!carrier.isValid(trackingNumber)) {
            throw new DomainException("error.shipment.trackingFormat", carrier.getDisplayName(), carrier.example());
        }
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public Carrier getCarrier() {
        return carrier;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public ShipmentStatus getStatus() {
        return status;
    }

    public LocalDate getShippedOn() {
        return shippedOn;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public long getVersion() {
        return version;
    }
}
