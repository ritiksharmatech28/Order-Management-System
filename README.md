# Order Management System

An event-driven backend microservice for managing order lifecycle, built to demonstrate production-style patterns: Kafka-based event publishing, Redis caching, PostgreSQL persistence, and a validated order state machine.

## Why this project

Built as a portfolio piece to demonstrate the same patterns used in production fintech systems: partitioned Kafka topics for ordered event delivery, cache-aside reads to reduce DB load, optimistic locking to prevent lost updates under concurrent writes, and a strict state machine so an order can never move through an invalid transition.

## Architecture

```
Client
  │
  ▼
OrderController (REST, validated input)
  │
  ▼
OrderService ──────► OrderRepository ──────► PostgreSQL
  │      │                                    (indexed on customerId, status)
  │      └──► Redis (cache-aside, 10 min TTL)
  │
  ▼
OrderEventProducer ──► Kafka topic "order-events" (keyed by orderId)
                              │
                              ▼
                     OrderEventConsumer (separate consumer group,
                     simulates a downstream notification service)
```

## Key design decisions

- **Kafka partitioning by orderId** — every event for a given order lands on the same partition, guaranteeing ordered delivery, while different orders spread across partitions for throughput. Consumer configured with exponential backoff retry so a transient downstream failure doesn't drop the message.
- **Order state machine** — status transitions are validated against an explicit allowed-transitions map (e.g. `DELIVERED` orders can never move back to `PROCESSING`). Invalid transitions return `409 Conflict` instead of silently corrupting state.
- **Cache-aside with Redis** — `GET /orders/{id}` is cached since reads (status polling, confirmation pages) far outnumber writes; the cache is evicted on every status update so reads never go stale.
- **Optimistic locking** (`@Version`) on the `Order` entity avoids lost updates when two requests race to update the same order.
- **Indexed queries** — `customerId` and `status` are indexed since those are the two filters every order-history and ops-dashboard query uses.
- **Consistent error responses** — a `@RestControllerAdvice` maps domain exceptions (not found, invalid transition, validation failure) to structured JSON errors with the right HTTP status, instead of leaking stack traces.

## Tech stack

Java 17 · Spring Boot 3 · Spring Data JPA · Apache Kafka · PostgreSQL · Redis · Spring Cache · springdoc-openapi · JUnit 5 / Mockito

## Running locally

```bash
# Start Postgres, Redis, Kafka + Zookeeper
docker-compose up -d

# Run the app
./mvnw spring-boot:run
```

API docs (Swagger UI): `http://localhost:8080/swagger-ui.html`

## API overview

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/orders` | Create an order, publishes `ORDER_CREATED` |
| GET | `/api/v1/orders/{id}` | Fetch order by id (Redis-cached) |
| GET | `/api/v1/orders?customerId=X` | Paginated order history for a customer |
| PATCH | `/api/v1/orders/{id}/status?status=X` | Transition order status (validated) |
| DELETE | `/api/v1/orders/{id}` | Cancel an order |

### Example

```bash
curl -X POST http://localhost:8080/api/v1/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId":"CUST-001","productSku":"SKU-123","quantity":2,"totalAmount":499.99}'
```

## Tests

```bash
./mvnw test
```

Unit tests cover the service layer's business rules: order creation, event publishing, and the state-machine validation (valid and invalid transitions).

## Possible extensions

- Dead-letter topic for events that exhaust retries
- Idempotency key on order creation to guard against duplicate submissions
- Outbox pattern to guarantee DB write + Kafka publish atomicity
