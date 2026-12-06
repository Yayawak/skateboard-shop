package com.skateshop.ordering.application;

import com.skateshop.common.money.Money;
import com.skateshop.ordering.domain.AddressSnapshot;
import com.skateshop.ordering.domain.Carrier;
import com.skateshop.ordering.domain.OrderStatus;
import com.skateshop.ordering.domain.PaymentStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Order page for customers (UC-10) and admins (FR-ADM-05). */
public record OrderDetailView(
        Long id,
        String orderNumber,
        Long userId,
        String customerName,
        String customerEmail,
        OrderStatus status,
        Money subtotal,
        Money shippingFee,
        Money total,
        AddressSnapshot address,
        Instant placedAt,
        Instant paymentDueAt,
        long version,
        List<Item> items,
        List<HistoryEntry> history,
        PaymentInfo payment,
        List<PaymentInfo> paymentAttempts,
        ShipmentInfo shipment) {

    public record Item(long variantId, String productSlug, String productName, String brand, String sku,
                       String option, Money unitPrice, int quantity, Money lineTotal, String art, int hue) {}

    public record HistoryEntry(OrderStatus from, OrderStatus to, String actor, String note, Instant at) {

        public boolean isNote() {
            return from == to;
        }
    }

    public record PaymentInfo(Long id, PaymentStatus status, Money amountDue, Money amountDeclared,
                              Instant transferredAt, boolean hasProof, String proofContentType, String rejectReason,
                              Instant verifiedAt, Instant createdAt) {

        public boolean amountMismatch() {
            return amountDeclared != null && amountDeclared.compareTo(amountDue) != 0;
        }

        public boolean proofIsPdf() {
            return "application/pdf".equals(proofContentType);
        }
    }

    public record ShipmentInfo(Long id, Carrier carrier, String trackingNumber, String trackingUrl, String status,
                               LocalDate shippedOn, Instant deliveredAt, long version) {}

    public int itemCount() {
        return items.stream().mapToInt(Item::quantity).sum();
    }

    public boolean canPay() {
        return status == OrderStatus.PENDING_PAYMENT;
    }

    public boolean canCustomerCancel() {
        return status.isCustomerCancellable();
    }

    public boolean isOverdue() {
        return status == OrderStatus.PENDING_PAYMENT && paymentDueAt != null && Instant.now().isAfter(paymentDueAt);
    }

    /** Last rejection reason to show above the upload form. */
    public String lastRejectReason() {
        return paymentAttempts.stream()
                .filter(p -> p.status() == PaymentStatus.REJECTED)
                .findFirst().map(PaymentInfo::rejectReason).orElse(null);
    }
}
