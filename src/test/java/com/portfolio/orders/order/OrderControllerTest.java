package com.portfolio.orders.order;

import com.portfolio.orders.config.SecurityConfig;
import com.portfolio.orders.order.OrderDtos.OrderResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
@Import(SecurityConfig.class)
class OrderControllerTest {

    @Autowired MockMvc mvc;
    @MockBean OrderService orderService;
    @MockBean UserDetailsService userDetailsService;

    private static final String VALID_ORDER = """
            {"items":[{"sku":"SKU-1","productName":"Keyboard","quantity":2,"unitPrice":49.99}]}
            """;

    @Test
    void requestsWithoutTokenAreRejected() throws Exception {
        mvc.perform(get("/api/orders/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void customerCreatesOrder() throws Exception {
        var response = new OrderResponse(7L, "alice", OrderStatus.CREATED, new BigDecimal("99.98"), List.of(), null, null);
        when(orderService.create(eq("alice"), any())).thenReturn(response);

        mvc.perform(post("/api/orders").with(customer("alice"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_ORDER))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/orders/7"))
                .andExpect(jsonPath("$.totalAmount").value(99.98));
    }

    @Test
    void emptyOrderIsA400WithProblemDetail() throws Exception {
        mvc.perform(post("/api/orders").with(customer("alice"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"items\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(orderService);
    }

    @Test
    void customerCannotChangeStatus() throws Exception {
        mvc.perform(patch("/api/orders/1/status").with(customer("alice"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PAID\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(orderService);
    }

    @Test
    void adminChangesStatus() throws Exception {
        var response = new OrderResponse(1L, "alice", OrderStatus.PAID, BigDecimal.TEN, List.of(), null, null);
        when(orderService.updateStatus(1L, OrderStatus.PAID)).thenReturn(response);

        mvc.perform(patch("/api/orders/1/status").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PAID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void invalidTransitionIsA409() throws Exception {
        when(orderService.updateStatus(1L, OrderStatus.DELIVERED))
                .thenThrow(new InvalidStatusTransitionException(OrderStatus.CREATED, OrderStatus.DELIVERED));

        mvc.perform(patch("/api/orders/1/status").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Cannot change order status from CREATED to DELIVERED"));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor customer(String name) {
        return jwt().jwt(j -> j.subject(name)).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
