package com.portfolio.orders.order;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderStatusTest {

    @ParameterizedTest
    @CsvSource({
            "CREATED, PAID, true",
            "CREATED, CANCELLED, true",
            "CREATED, SHIPPED, false",
            "PAID, PACKED, true",
            "PAID, CANCELLED, true",
            "PACKED, SHIPPED, true",
            "PACKED, CANCELLED, false",
            "SHIPPED, DELIVERED, true",
            "DELIVERED, CANCELLED, false",
            "CANCELLED, PAID, false"
    })
    void allowsOnlyValidTransitions(OrderStatus from, OrderStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }

    @Test
    void orderRejectsInvalidTransition() {
        Order order = new Order("alice");
        assertThatThrownBy(() -> order.changeStatus(OrderStatus.DELIVERED))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("CREATED to DELIVERED");
    }
}
