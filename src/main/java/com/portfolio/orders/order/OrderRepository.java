package com.portfolio.orders.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    /** One query for the order and its items (fetch join) instead of 1 + N. */
    @EntityGraph(attributePaths = "items")
    Optional<Order> findWithItemsById(Long id);

    // Paged lists don't fetch-join the collection (that would paginate in memory);
    // items for the whole page are loaded in one batch via hibernate.default_batch_fetch_size.
    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    Page<Order> findByCustomerUsername(String customerUsername, Pageable pageable);

    Page<Order> findByCustomerUsernameAndStatus(String customerUsername, OrderStatus status, Pageable pageable);
}
