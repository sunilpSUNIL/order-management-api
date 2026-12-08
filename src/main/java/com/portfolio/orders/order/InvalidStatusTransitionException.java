package com.portfolio.orders.order;

import com.portfolio.orders.common.ConflictException;

public class InvalidStatusTransitionException extends ConflictException {
    public InvalidStatusTransitionException(OrderStatus from, OrderStatus to) {
        super("Cannot change order status from " + from + " to " + to);
    }
}
