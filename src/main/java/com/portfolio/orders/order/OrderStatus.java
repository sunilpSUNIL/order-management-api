package com.portfolio.orders.order;

/**
 * Order lifecycle. Allowed moves:
 * CREATED -> PAID -> PACKED -> SHIPPED -> DELIVERED, and CANCELLED from CREATED or PAID.
 */
public enum OrderStatus {
    CREATED, PAID, PACKED, SHIPPED, DELIVERED, CANCELLED;

    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case CREATED -> next == PAID || next == CANCELLED;
            case PAID -> next == PACKED || next == CANCELLED;
            case PACKED -> next == SHIPPED;
            case SHIPPED -> next == DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
    }
}
