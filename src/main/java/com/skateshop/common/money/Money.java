package com.skateshop.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Objects;

/** Amount in Thai Baht, always scale 2, HALF_UP (ADR-007). Immutable. */
public record Money(BigDecimal amount) implements Comparable<Money> {

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        Objects.requireNonNull(amount, "amount");
        amount = amount.setScale(2, RoundingMode.HALF_UP);
    }

    public static Money of(long baht) {
        return new Money(BigDecimal.valueOf(baht));
    }

    public static Money of(String amount) {
        return new Money(new BigDecimal(amount));
    }

    public static Money of(BigDecimal amount) {
        return amount == null ? null : new Money(amount);
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money minus(Money other) {
        return new Money(amount.subtract(other.amount));
    }

    public Money times(int quantity) {
        return new Money(amount.multiply(BigDecimal.valueOf(quantity)));
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean isPositive() {
        return amount.signum() > 0;
    }

    public boolean isGreaterThan(Money other) {
        return compareTo(other) > 0;
    }

    public boolean isLessThan(Money other) {
        return compareTo(other) < 0;
    }

    public static Money max(Money a, Money b) {
        return a.compareTo(b) >= 0 ? a : b;
    }

    /** Percentage discount from {@code compareAt} to this price, rounded down (e.g. 15). */
    public int percentOff(Money compareAt) {
        if (compareAt == null || !compareAt.isGreaterThan(this)) {
            return 0;
        }
        return compareAt.amount.subtract(amount)
                .multiply(BigDecimal.valueOf(100))
                .divide(compareAt.amount, 0, RoundingMode.DOWN)
                .intValue();
    }

    /** "฿1,290" or "฿1,290.50" — what customers see. */
    public String display() {
        DecimalFormat format = new DecimalFormat(
                amount.stripTrailingZeros().scale() <= 0 ? "#,##0" : "#,##0.00",
                DecimalFormatSymbols.getInstance(Locale.US));
        return "฿" + format.format(amount);
    }

    /** "3840.00" — for forms and payment payloads. */
    public String plain() {
        return amount.toPlainString();
    }

    @Override
    public int compareTo(Money o) {
        return amount.compareTo(o.amount);
    }

    @Override
    public String toString() {
        return display();
    }
}
