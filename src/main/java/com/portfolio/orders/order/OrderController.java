package com.portfolio.orders.order;

import com.portfolio.orders.common.PageResponse;
import com.portfolio.orders.order.OrderDtos.CreateOrderRequest;
import com.portfolio.orders.order.OrderDtos.OrderResponse;
import com.portfolio.orders.order.OrderDtos.UpdateStatusRequest;
import com.portfolio.orders.shipment.ShipmentDtos.CreateShipmentRequest;
import com.portfolio.orders.shipment.ShipmentDtos.ShipmentEventRequest;
import com.portfolio.orders.shipment.ShipmentDtos.TrackingResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(summary = "Create an order for the logged-in user")
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest request,
                                                Authentication authentication,
                                                UriComponentsBuilder uriBuilder) {
        OrderResponse created = orderService.create(authentication.getName(), request);
        var location = uriBuilder.path("/api/orders/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one order (customers can only see their own)")
    public OrderResponse get(@PathVariable Long id, Authentication authentication) {
        return orderService.get(id, CurrentUser.from(authentication));
    }

    @GetMapping
    @Operation(summary = "List orders, newest first, optionally filtered by status")
    public PageResponse<OrderResponse> list(@RequestParam(required = false) OrderStatus status,
                                            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
                                            Authentication authentication) {
        return orderService.list(CurrentUser.from(authentication), status, pageable);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Move an order to its next status (admin)")
    public OrderResponse updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateStatusRequest request) {
        return orderService.updateStatus(id, request.status());
    }

    @PostMapping("/{id}/shipment")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ship a PACKED order with a carrier and tracking number (admin)")
    public TrackingResponse createShipment(@PathVariable Long id, @Valid @RequestBody CreateShipmentRequest request) {
        return orderService.createShipment(id, request);
    }

    @PostMapping("/{id}/shipment/events")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Add a tracking event; a DELIVERED event completes the order (admin)")
    public TrackingResponse addShipmentEvent(@PathVariable Long id, @Valid @RequestBody ShipmentEventRequest request) {
        return orderService.addShipmentEvent(id, request);
    }

    @GetMapping("/{id}/tracking")
    @Operation(summary = "Shipment tracking for an order")
    public TrackingResponse tracking(@PathVariable Long id, Authentication authentication) {
        return orderService.tracking(id, CurrentUser.from(authentication));
    }
}
