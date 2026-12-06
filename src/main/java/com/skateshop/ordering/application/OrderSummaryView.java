package com.skateshop.ordering.application;

import com.skateshop.common.money.Money;
import com.skateshop.ordering.domain.OrderStatus;
import java.time.Instant;
import java.util.List;

/** One row in "คำสั่งซื้อของฉัน" or the admin order list. */
public record OrderSummaryView(String orderNumber, OrderStatus status, Money total, int itemCount, Instant placedAt,
                               Instant paymentDueAt, String customerName, String customerEmail, String customerPhone,
                               boolean amountMismatch, List<Thumb> thumbs) {

    public record Thumb(String art, int hue, String imageKey) {}
}
