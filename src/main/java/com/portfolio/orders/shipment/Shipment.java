package com.portfolio.orders.shipment;

import com.portfolio.orders.order.Order;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "shipment")
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", unique = true)
    private Order order;

    @Column(nullable = false, length = 50)
    private String carrier;

    @Column(name = "tracking_number", nullable = false, length = 100)
    private String trackingNumber;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("occurredAt ASC")
    private List<ShipmentEvent> events = new ArrayList<>();

    protected Shipment() {
    }

    public Shipment(Order order, String carrier, String trackingNumber) {
        this.order = order;
        this.carrier = carrier;
        this.trackingNumber = trackingNumber;
        this.createdAt = Instant.now();
    }

    public ShipmentEvent addEvent(String status, String location, String description) {
        var event = new ShipmentEvent(this, status, location, description);
        events.add(event);
        return event;
    }

    public Long getId() { return id; }
    public Order getOrder() { return order; }
    public String getCarrier() { return carrier; }
    public String getTrackingNumber() { return trackingNumber; }
    public Instant getCreatedAt() { return createdAt; }
    public List<ShipmentEvent> getEvents() { return Collections.unmodifiableList(events); }
}
