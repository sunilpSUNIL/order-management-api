package com.portfolio.orders.shipment;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {

    @EntityGraph(attributePaths = {"events", "order"})
    Optional<Shipment> findByOrderId(Long orderId);

    boolean existsByOrderId(Long orderId);
}
