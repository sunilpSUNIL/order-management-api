package com.portfolio.orders.order;

import com.portfolio.orders.common.ConflictException;
import com.portfolio.orders.common.NotFoundException;
import com.portfolio.orders.order.OrderDtos.CreateOrderRequest;
import com.portfolio.orders.order.OrderDtos.OrderItemRequest;
import com.portfolio.orders.shipment.Shipment;
import com.portfolio.orders.shipment.ShipmentDtos.CreateShipmentRequest;
import com.portfolio.orders.shipment.ShipmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock OrderRepository orders;
    @Mock ShipmentRepository shipments;
    @InjectMocks OrderService service;

    private static final CurrentUser ALICE = new CurrentUser("alice", false);
    private static final CurrentUser ADMIN = new CurrentUser("admin", true);

    @Test
    void createCalculatesTotalAndOwner() {
        when(orders.save(any())).thenAnswer(inv -> inv.getArgument(0));
        var request = new CreateOrderRequest(List.of(
                new OrderItemRequest("SKU-1", "Keyboard", 2, new BigDecimal("49.99")),
                new OrderItemRequest("SKU-2", "Mouse", 1, new BigDecimal("20.02"))));

        var response = service.create("alice", request);

        assertThat(response.customer()).isEqualTo("alice");
        assertThat(response.status()).isEqualTo(OrderStatus.CREATED);
        assertThat(response.totalAmount()).isEqualByComparingTo("120.00");
        assertThat(response.items()).hasSize(2);
    }

    @Test
    void customerCannotSeeSomeoneElsesOrder() {
        when(orders.findWithItemsById(1L)).thenReturn(Optional.of(new Order("bob")));

        assertThatThrownBy(() -> service.get(1L, ALICE)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void adminCanSeeAnyOrder() {
        when(orders.findWithItemsById(1L)).thenReturn(Optional.of(new Order("bob")));

        assertThat(service.get(1L, ADMIN).customer()).isEqualTo("bob");
    }

    @Test
    void statusEndpointCannotSkipTheShipmentStep() {
        assertThatThrownBy(() -> service.updateStatus(1L, OrderStatus.SHIPPED))
                .isInstanceOf(ConflictException.class);
        verifyNoInteractions(orders);
    }

    @Test
    void shipmentRequiresAPackedOrder() {
        when(orders.findById(1L)).thenReturn(Optional.of(new Order("alice"))); // still CREATED
        when(shipments.existsByOrderId(1L)).thenReturn(false);

        assertThatThrownBy(() -> service.createShipment(1L, new CreateShipmentRequest("DHL", "TRK1")))
                .isInstanceOf(InvalidStatusTransitionException.class);
        verify(shipments, never()).save(any());
    }

    @Test
    void shipmentIsCreatedForPackedOrder() {
        Order order = new Order("alice");
        order.changeStatus(OrderStatus.PAID);
        order.changeStatus(OrderStatus.PACKED);
        when(orders.findById(1L)).thenReturn(Optional.of(order));
        when(shipments.existsByOrderId(1L)).thenReturn(false);
        when(shipments.save(any(Shipment.class))).thenAnswer(inv -> inv.getArgument(0));

        var tracking = service.createShipment(1L, new CreateShipmentRequest("DHL", "TRK1"));

        assertThat(tracking.orderStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(tracking.events()).extracting("status").containsExactly("PICKED_UP");
    }

    @Test
    void secondShipmentForSameOrderIsRejected() {
        when(orders.findById(1L)).thenReturn(Optional.of(new Order("alice")));
        when(shipments.existsByOrderId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.createShipment(1L, new CreateShipmentRequest("DHL", "TRK1")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already has a shipment");
    }
}
