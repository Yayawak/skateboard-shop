package com.skateshop.ordering;

import static org.assertj.core.api.Assertions.assertThat;

import com.skateshop.ordering.domain.OrderStatus;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** T-13: the transition table in docs/04 §1, checked pair by pair (64 cases). */
class OrderStatusTest {

    private static final Map<OrderStatus, Set<OrderStatus>> DOCS_TABLE = Map.of(
            OrderStatus.PENDING_PAYMENT, EnumSet.of(OrderStatus.PAYMENT_REVIEW, OrderStatus.CANCELLED, OrderStatus.EXPIRED),
            OrderStatus.PAYMENT_REVIEW, EnumSet.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PAID, OrderStatus.CANCELLED),
            OrderStatus.PAID, EnumSet.of(OrderStatus.PROCESSING, OrderStatus.CANCELLED),
            OrderStatus.PROCESSING, EnumSet.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED),
            OrderStatus.SHIPPED, EnumSet.of(OrderStatus.COMPLETED),
            OrderStatus.COMPLETED, EnumSet.noneOf(OrderStatus.class),
            OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class),
            OrderStatus.EXPIRED, EnumSet.noneOf(OrderStatus.class));

    static Stream<Arguments> allPairs() {
        return Stream.of(OrderStatus.values())
                .flatMap(from -> Stream.of(OrderStatus.values()).map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @MethodSource("allPairs")
    @DisplayName("T-13 transition ตรงตามตารางใน docs/04")
    void matchesDocumentedTable(OrderStatus from, OrderStatus to) {
        assertThat(from.canTransitionTo(to)).isEqualTo(DOCS_TABLE.get(from).contains(to));
    }

    @Test
    void stockCommittedOnlyAfterPayment() {
        assertThat(EnumSet.allOf(OrderStatus.class).stream().filter(OrderStatus::isStockCommitted))
                .containsExactlyInAnyOrder(OrderStatus.PAID, OrderStatus.PROCESSING, OrderStatus.SHIPPED,
                        OrderStatus.COMPLETED);
    }

    @Test
    void customerMayCancelOnlyBeforePayment() {
        assertThat(EnumSet.allOf(OrderStatus.class).stream().filter(OrderStatus::isCustomerCancellable))
                .containsExactlyInAnyOrder(OrderStatus.PENDING_PAYMENT, OrderStatus.PAYMENT_REVIEW);
    }
}
