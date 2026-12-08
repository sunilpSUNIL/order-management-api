package com.portfolio.orders.order;

import com.portfolio.orders.common.ConflictException;
import com.portfolio.orders.common.NotFoundException;
import com.portfolio.orders.common.PageResponse;
import com.portfolio.orders.order.OrderDtos.CreateOrderRequest;
import com.portfolio.orders.order.OrderDtos.OrderResponse;
import com.portfolio.orders.shipment.Shipment;
import com.portfolio.orders.shipment.ShipmentDtos.CreateShipmentRequest;
import com.portfolio.orders.shipment.ShipmentDtos.ShipmentEventRequest;
import com.portfolio.orders.shipment.ShipmentDtos.TrackingResponse;
import com.portfolio.orders.shipment.ShipmentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class OrderService {

    private final OrderRepository orders;
    private final ShipmentRepository shipments;

    public OrderService(OrderRepository orders, ShipmentRepository shipments) {
        this.orders = orders;
        this.shipments = shipments;
    }

    public OrderResponse create(String username, CreateOrderRequest request) {
        Order order = new Order(username);
        request.items().forEach(i -> order.addItem(new OrderItem(i.sku(), i.productName(), i.quantity(), i.unitPrice())));
        return OrderResponse.from(orders.save(order));
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long id, CurrentUser user) {
        return OrderResponse.from(loadVisible(id, user));
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> list(CurrentUser user, OrderStatus status, Pageable pageable) {
        Page<Order> page;
        if (user.admin()) {
            page = status == null ? orders.findAll(pageable) : orders.findByStatus(status, pageable);
        } else {
            page = status == null
                    ? orders.findByCustomerUsername(user.username(), pageable)
                    : orders.findByCustomerUsernameAndStatus(user.username(), status, pageable);
        }
        return PageResponse.from(page.map(OrderResponse::from));
    }

    public OrderResponse updateStatus(Long id, OrderStatus next) {
        if (next == OrderStatus.SHIPPED) {
            throw new ConflictException("Orders are shipped by creating a shipment: POST /api/orders/" + id + "/shipment");
        }
        Order order = orders.findWithItemsById(id).orElseThrow(() -> orderNotFound(id));
        order.changeStatus(next);
        return OrderResponse.from(order);
    }

    public TrackingResponse createShipment(Long id, CreateShipmentRequest request) {
        Order order = orders.findById(id).orElseThrow(() -> orderNotFound(id));
        if (shipments.existsByOrderId(id)) {
            throw new ConflictException("Order " + id + " already has a shipment");
        }
        order.changeStatus(OrderStatus.SHIPPED); // only allowed from PACKED
        Shipment shipment = shipments.save(new Shipment(order, request.carrier(), request.trackingNumber()));
        shipment.addEvent("PICKED_UP", null, "Handed over to " + request.carrier());
        return TrackingResponse.from(order, shipment);
    }

    public TrackingResponse addShipmentEvent(Long id, ShipmentEventRequest request) {
        Shipment shipment = shipments.findByOrderId(id)
                .orElseThrow(() -> new NotFoundException("Order " + id + " has no shipment"));
        Order order = shipment.getOrder();
        var event = shipment.addEvent(request.status(), request.location(), request.description());
        if ("DELIVERED".equals(event.getStatus()) && order.getStatus() == OrderStatus.SHIPPED) {
            order.changeStatus(OrderStatus.DELIVERED);
        }
        return TrackingResponse.from(order, shipment);
    }

    @Transactional(readOnly = true)
    public TrackingResponse tracking(Long id, CurrentUser user) {
        Order order = loadVisible(id, user);
        Shipment shipment = shipments.findByOrderId(id)
                .orElseThrow(() -> new NotFoundException("Order " + id + " has not been shipped yet"));
        return TrackingResponse.from(order, shipment);
    }

    /** Customers only see their own orders; other people's orders look like they don't exist. */
    private Order loadVisible(Long id, CurrentUser user) {
        Order order = orders.findWithItemsById(id).orElseThrow(() -> orderNotFound(id));
        if (!user.admin() && !order.getCustomerUsername().equals(user.username())) {
            throw orderNotFound(id);
        }
        return order;
    }

    private static NotFoundException orderNotFound(Long id) {
        return new NotFoundException("Order " + id + " not found");
    }
}
