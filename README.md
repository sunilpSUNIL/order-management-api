# Order Management API

![CI](https://github.com/sunilpSUNIL/order-management-api/actions/workflows/ci.yml/badge.svg)

A production-style REST API for **orders, order status workflow and shipment tracking**, built with
**Spring Boot 3, Java 21, Spring Security (JWT), Spring Data JPA, PostgreSQL and Flyway**, tested with
**JUnit 5, Mockito and Testcontainers**, documented with **OpenAPI/Swagger**, containerized with **Docker**
and built by **GitHub Actions**.

## Tech stack

| Area | Used |
|---|---|
| Language / framework | Java 21, Spring Boot 3.3, Spring MVC |
| Security | Spring Security 6, stateless JWT (HS256) via the built-in OAuth2 resource server, BCrypt, role-based access (`ADMIN`, `CUSTOMER`) |
| Data | PostgreSQL 16, Spring Data JPA / Hibernate 6, Flyway migrations, optimistic locking |
| API | REST, validation (Jakarta Bean Validation), RFC 7807 problem-detail errors, pagination, OpenAPI 3 + Swagger UI |
| Testing | JUnit 5, Mockito, `@WebMvcTest` with Spring Security test, Testcontainers (real PostgreSQL) |
| Delivery | Multi-stage Dockerfile (non-root), docker-compose, GitHub Actions CI |

## Run it

**With Docker (one command):**

```bash
docker compose up --build
```

**Or locally** (Java 21 + a PostgreSQL database named `orders`, user/password `orders`):

```bash
./mvnw spring-boot:run
```

Then open **Swagger UI: http://localhost:8080/swagger-ui.html**

Demo users are created on first start: `admin` / `admin123` and `customer` / `customer123`
(set `SEED_USERS=false` in production, and always set your own `JWT_SECRET`).

## API

| Method | Endpoint | Who | What |
|---|---|---|---|
| POST | `/api/auth/login` | public | Username + password → JWT |
| POST | `/api/orders` | any user | Create an order (total is calculated server-side) |
| GET | `/api/orders?status=&page=&size=&sort=` | any user | Paged list; customers see only their own orders |
| GET | `/api/orders/{id}` | owner / admin | Order with items |
| PATCH | `/api/orders/{id}/status` | admin | Move to the next status |
| POST | `/api/orders/{id}/shipment` | admin | Ship a `PACKED` order (carrier + tracking number) |
| POST | `/api/orders/{id}/shipment/events` | admin | Add a tracking event; `DELIVERED` completes the order |
| GET | `/api/orders/{id}/tracking` | owner / admin | Shipment and tracking history |

```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"customer","password":"customer123"}' | jq -r .accessToken)

curl -X POST localhost:8080/api/orders -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"items":[{"sku":"KB-1","productName":"Keyboard","quantity":2,"unitPrice":49.99}]}'
```

### Order workflow

```
CREATED ─► PAID ─► PACKED ─► SHIPPED ─► DELIVERED
   │         │
   └─────────┴──► CANCELLED
```

Invalid moves (for example `CREATED → DELIVERED`) return **409 Conflict**. An order can only become
`SHIPPED` by creating a shipment, so every shipped order has a tracking number.

## Design notes

- **No N+1 queries.** A single order is loaded with its items in one query (`@EntityGraph`). Paged
  lists don't fetch-join the collection (that would paginate in memory); instead
  `hibernate.default_batch_fetch_size` loads the items for the whole page in one extra query.
  `open-in-view` is off so lazy loading can't leak into the web layer.
- **Schema owned by Flyway.** Hibernate runs with `ddl-auto: validate`, so a mapping that doesn't
  match the migrations fails at startup instead of in production.
- **Optimistic locking** (`@Version`) stops two admins from overwriting each other's status change (409).
- **Security without custom filters.** JWTs are issued with `JwtEncoder` and checked by Spring Security's
  resource server; roles come from a `roles` claim. Method security (`@PreAuthorize`) protects admin
  endpoints, and customers get 404 (not 403) for other people's orders so IDs can't be probed.
- **Consistent errors.** Every error is an RFC 7807 `application/problem+json` body.
- **DTOs, not entities,** in the API (Java records).

## Spring Boot 3 / Java 21 migration checklist

Things this project already does that a Spring Boot 2.7 / Java 11 service needs to change when upgrading:

- `javax.*` → `jakarta.*` imports (persistence, validation, servlet). OpenRewrite's
  `UpgradeSpringBoot_3_x` recipe automates most of this.
- `WebSecurityConfigurerAdapter` (removed) → a `SecurityFilterChain` bean with the lambda DSL;
  `antMatchers` → `requestMatchers`; `@EnableGlobalMethodSecurity` → `@EnableMethodSecurity`.
- Hibernate 5 → 6: check native queries, custom types, ID generators and enum/`Instant` column mappings.
- Flyway 10 needs the separate `flyway-database-postgresql` module.
- springfox (unsupported) → springdoc-openapi 2.
- Upgrade in steps (2.7 → 3.0 on Java 17 → latest 3.x on Java 21), with integration tests on the
  critical flows first.

## Tests

```bash
./mvnw verify
```

- `OrderStatusTest`: the status workflow rules
- `OrderServiceTest`: business rules with Mockito (totals, ownership, shipping rules)
- `OrderControllerTest`: web layer + security (401 / 403 / 400 / 409, JSON shape)
- `OrderFlowIntegrationTest`: full flow against real PostgreSQL in Docker via Testcontainers
  (skipped automatically if Docker isn't running; always runs in CI)
