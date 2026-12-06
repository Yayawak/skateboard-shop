package com.skateshop.ordering.application;

import com.skateshop.catalog.domain.ShippingClass;
import com.skateshop.common.config.ShopProperties;
import com.skateshop.common.money.Money;
import java.util.Collection;
import org.springframework.stereotype.Service;

/**
 * FR-SHP-06 / BR-04: total = Σ lines + shipping. Shipping is the most expensive class in the order, free above the
 * threshold. Prices include VAT.
 */
@Service
public class PricingService {

    private final ShopProperties.Shipping shipping;

    public PricingService(ShopProperties props) {
        this.shipping = props.shipping();
    }

    public record PricedLine(Money unitPrice, int quantity, ShippingClass shippingClass) {}

    public record Quote(Money subtotal, Money shippingFee, Money total, Money freeShippingRemaining,
                        boolean oversize) {

        public boolean freeShipping() {
            return shippingFee.isZero() && subtotal.isPositive();
        }

        /** 0–100 for the "อีก ฿310 ส่งฟรี" progress bar. */
        public int freeShippingProgress(Money threshold) {
            if (threshold.isZero()) {
                return 100;
            }
            return (int) Math.min(100, subtotal.amount().multiply(java.math.BigDecimal.valueOf(100))
                    .divide(threshold.amount(), 0, java.math.RoundingMode.DOWN).longValue());
        }
    }

    public Quote quote(Collection<PricedLine> lines) {
        Money subtotal = lines.stream().map(l -> l.unitPrice().times(l.quantity())).reduce(Money.ZERO, Money::plus);
        boolean oversize = lines.stream().anyMatch(l -> l.shippingClass() == ShippingClass.OVERSIZE);
        Money threshold = freeThreshold();
        Money fee;
        if (lines.isEmpty() || !subtotal.isLessThan(threshold)) {
            fee = Money.ZERO;
        } else {
            fee = oversize ? new Money(shipping.oversizeFee()) : new Money(shipping.standardFee());
        }
        Money remaining = subtotal.isLessThan(threshold) ? threshold.minus(subtotal) : Money.ZERO;
        return new Quote(subtotal, fee, subtotal.plus(fee), remaining, oversize);
    }

    public Money freeThreshold() {
        return new Money(shipping.freeThreshold());
    }

    public Money standardFee() {
        return new Money(shipping.standardFee());
    }

    public Money oversizeFee() {
        return new Money(shipping.oversizeFee());
    }
}
