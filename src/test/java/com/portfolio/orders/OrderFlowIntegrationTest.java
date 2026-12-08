package com.portfolio.orders;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * End-to-end test against a real PostgreSQL in Docker: Flyway migrations, JPA mappings,
 * real JWTs from /api/auth/login, and the full order -> shipment -> delivery flow.
 * Skipped automatically when Docker is not available (it always runs in CI).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class OrderFlowIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired MockMvc mvc;

    @Test
    void customerOrdersAndAdminShipsAndDelivers() throws Exception {
        String customer = login("customer", "customer123");
        String admin = login("admin", "admin123");

        String created = mvc.perform(json(post("/api/orders"), customer, """
                        {"items":[{"sku":"KB-1","productName":"Keyboard","quantity":2,"unitPrice":49.99},
                                  {"sku":"MS-1","productName":"Mouse","quantity":1,"unitPrice":20.02}]}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.totalAmount").value(120.00))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(created, "$.id");

        // customers can't move the workflow, and can't skip steps
        mvc.perform(json(patch("/api/orders/{id}/status", id), customer, "{\"status\":\"PAID\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(json(patch("/api/orders/{id}/status", id), admin, "{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isConflict());

        mvc.perform(json(patch("/api/orders/{id}/status", id), admin, "{\"status\":\"PAID\"}"))
                .andExpect(status().isOk());
        mvc.perform(json(patch("/api/orders/{id}/status", id), admin, "{\"status\":\"PACKED\"}"))
                .andExpect(status().isOk());

        mvc.perform(json(post("/api/orders/{id}/shipment", id), admin, "{\"carrier\":\"DHL\",\"trackingNumber\":\"DHL123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderStatus").value("SHIPPED"));
        mvc.perform(json(post("/api/orders/{id}/shipment/events", id), admin,
                        "{\"status\":\"delivered\",\"location\":\"Bengaluru\",\"description\":\"Left at front door\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderStatus").value("DELIVERED"));

        mvc.perform(get("/api/orders/{id}/tracking", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.events", hasSize(2)))
                .andExpect(jsonPath("$.events[1].status").value("DELIVERED"));

        mvc.perform(get("/api/orders?status=DELIVERED").header(HttpHeaders.AUTHORIZATION, "Bearer " + customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].items", hasSize(2)));
    }

    @Test
    void wrongPasswordIs401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String token, String body) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }
}
