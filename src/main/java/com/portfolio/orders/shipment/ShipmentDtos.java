package com.portfolio.orders.shipment;

import com.portfolio.orders.order.Order;
import com.portfolio.orders.order.OrderStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ShipmentDtos {

    private ShipmentDtos() {
    }

    public record CreateShipmentRequest(
            @NotBlank @Size(max = 50) String carrier,
            @NotBlank @Size(max = 100) String trackingNumber) {
    }

    public record ShipmentEventRequest(
            @NotBlank @Size(max = 30) String status,
            @Size(max = 200) String location,
            @Size(max = 500) String description) {
    }

    public record TrackingEventResponse(String status, String location, String description, Instant occurredAt) {
    }

    public record TrackingResponse(Long orderId, OrderStatus orderStatus, String carrier, String trackingNumber,
                                   List<TrackingEventResponse> events) {
        public static TrackingResponse from(Order order, Shipment shipment) {
            return new TrackingResponse(order.getId(), order.getStatus(), shipment.getCarrier(),
                    shipment.getTrackingNumber(),
                    shipment.getEvents().stream()
                            .map(e -> new TrackingEventResponse(e.getStatus(), e.getLocation(), e.getDescription(), e.getOccurredAt()))
                            .toList());
        }
    }
}
