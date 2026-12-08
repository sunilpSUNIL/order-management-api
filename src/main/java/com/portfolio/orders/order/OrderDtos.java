package com.portfolio.orders.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Request and response bodies for the orders API. Entities are never exposed directly. */
public final class OrderDtos {

    private OrderDtos() {
    }

    public record CreateOrderRequest(
            @NotEmpty(message = "An order needs at least one item") @Size(max = 100) List<@Valid OrderItemRequest> items) {
    }

    public record OrderItemRequest(
            @NotBlank @Size(max = 64) String sku,
            @NotBlank @Size(max = 200) String productName,
            @Min(1) @Max(1000) int quantity,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal unitPrice) {
    }

    public record UpdateStatusRequest(@NotNull OrderStatus status) {
    }

    public record OrderItemResponse(String sku, String productName, int quantity, BigDecimal unitPrice) {
        static OrderItemResponse from(OrderItem item) {
            return new OrderItemResponse(item.getSku(), item.getProductName(), item.getQuantity(), item.getUnitPrice());
        }
    }

    public record OrderResponse(Long id, String customer, OrderStatus status, BigDecimal totalAmount,
                                List<OrderItemResponse> items, Instant createdAt, Instant updatedAt) {
        public static OrderResponse from(Order order) {
            return new OrderResponse(order.getId(), order.getCustomerUsername(), order.getStatus(),
                    order.getTotalAmount(), order.getItems().stream().map(OrderItemResponse::from).toList(),
                    order.getCreatedAt(), order.getUpdatedAt());
        }
    }
}
