# Order Events Platform (Spring Boot + Kafka + PostgreSQL)

Event-driven order processing with three microservices and an HTML email notification step.
An order is placed, payment is processed, the order is confirmed or cancelled, and the customer gets an email at each stage.
Reliable messaging is the focus: transactional outbox, idempotent consumers, retries and dead-letter topics.

## Flow (choreography saga)

```
POST /api/orders
      |
 order-service      saves order (CREATED) + outbox row in ONE transaction
      |  order.created
      +--------------------------------------+
      v                                      v
 payment-service                       notification-service
  charges (simulated gateway)           "Order received" email
  saves payment + outbox row
      |  payment.completed   or   payment.failed
      v
 order-service
  completed -> order CONFIRMED          failed -> order CANCELLED (compensation) + reason
      |  order.confirmed                     |  order.cancelled
      +------------------+-------------------+
                         v
                 notification-service
                  "Order confirmed" or "Order cancelled" email
```

| Topic | Producer | Consumer(s) |
|---|---|---|
| `order.created` | order-service | payment-service, notification-service |
| `payment.completed` | payment-service | order-service |
| `payment.failed` | payment-service | order-service |
| `order.confirmed` | order-service | notification-service |
| `order.cancelled` | order-service | notification-service |
| `<topic>.DLT` | the consuming service's error handler | none (inspect manually) |

Each service has its own database on one Postgres container: `orders_db`, `payments_db`, `notifications_db`.

## Tech
Java 17, Spring Boot 3.3, Spring Data JPA, Spring Kafka, PostgreSQL 16, Flyway, Thymeleaf HTML email, Docker Compose, JUnit 5 + Mockito.

## Run

```bash
docker compose up --build
```
Or run only the infrastructure and start the three services from IntelliJ:
```bash
docker compose up -d postgres kafka mailpit
```
If your Postgres volume already exists, `init-db.sql` will not run again, so create the new database once:
```bash
docker compose exec postgres psql -U app -c "CREATE DATABASE payments_db;"
```

## Try it

```bash
# 1. Successful payment (amount within the simulated limit of 50000)
curl -X POST localhost:8080/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"test@example.com","amount":499.00}'
# -> order goes CREATED -> CONFIRMED; two emails: "Order received" then "Order confirmed"

# 2. Failed payment (amount above the limit)
curl -X POST localhost:8080/api/orders -H "Content-Type: application/json" \
  -d '{"customerEmail":"test@example.com","amount":75000.00}'
# -> order goes CREATED -> CANCELLED with a reason; emails: "Order received" then "Order cancelled"

# 3. Check results
curl localhost:8080/api/orders/<orderId>              # status + cancelReason
curl localhost:8082/api/payments/order/<orderId>      # payment SUCCESS / FAILED
```
Open http://localhost:8025 (Mailpit) to preview the HTML emails.

## Email settings
Defaults send to Mailpit. For Gmail, set these environment variables on `notification-service` (never commit them):
`MAIL_HOST=smtp.gmail.com MAIL_PORT=587 MAIL_USERNAME=<you> MAIL_PASSWORD=<app password> MAIL_AUTH=true MAIL_STARTTLS=true`

## Tests
```bash
cd order-service && mvn test
cd payment-service && mvn test
```

## Key design decisions

| Problem | Solution |
|---|---|
| Save to DB and publish to Kafka must not diverge (dual write) | Transactional outbox in order-service and payment-service |
| Kafka delivers a message twice | `processed_events` table checked in the same transaction (all three services) |
| Payment fails after the order exists | Saga: `payment.failed` -> order-service cancels the order (compensating action) |
| One bad message blocks a partition | Retry with backoff, then `<topic>.DLT`; malformed payloads skip retries |
| Events for one order must stay in order | Message key = orderId |
| Payment provider coupling | `PaymentGateway` interface with a simulated implementation |
| Schema drift | Flyway migrations, `ddl-auto: validate` |

## Not implemented (be honest in interviews)
- Real payment gateway: payment is simulated (approve up to a limit, decline above it).
- Authentication, order listing, and manual cancel/refund endpoints.
- Nobody consumes the DLT topics automatically (no alert or replay tool).
- Single Kafka broker, no Testcontainers integration tests, and the outbox poller is not safe for multiple instances yet (needs `SKIP LOCKED`).

## Resume bullets
**Order Events Platform** | Java, Spring Boot, Kafka, PostgreSQL, Docker
- Built an event-driven order system with three Spring Boot microservices (order, payment, notification) communicating over Apache Kafka
- Implemented a choreography-based saga: payment results confirm or cancel orders, with compensation on failure
- Used the transactional outbox pattern and idempotent consumers with retry, backoff and dead-letter topics to guarantee no lost or duplicate processing
- Sent templated HTML emails (Thymeleaf) for order received, confirmed and cancelled; containerised everything with Docker Compose; schema managed with Flyway
