package com.portfolio.orders.shipment;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "shipment_event")
public class ShipmentEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipment_id")
    private Shipment shipment;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(length = 200)
    private String location;

    @Column(length = 500)
    private String description;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected ShipmentEvent() {
    }

    ShipmentEvent(Shipment shipment, String status, String location, String description) {
        this.shipment = shipment;
        this.status = status.trim().toUpperCase(Locale.ROOT);
        this.location = location;
        this.description = description;
        this.occurredAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getStatus() { return status; }
    public String getLocation() { return location; }
    public String getDescription() { return description; }
    public Instant getOccurredAt() { return occurredAt; }
}
