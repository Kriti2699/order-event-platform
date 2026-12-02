# Interview Q&A: payment service and the order saga

**1. Explain the flow when a customer places an order.**
order-service saves the order as CREATED and an `order.created` outbox row in one transaction. The outbox publisher sends it to Kafka. payment-service consumes it, charges through its gateway, saves the payment and writes `payment.completed` or `payment.failed` to its own outbox. order-service consumes that result and sets the order to CONFIRMED or CANCELLED, publishing `order.confirmed` or `order.cancelled`. notification-service consumes each stage and sends an HTML email.

**2. What is a saga, and which type is this?**
A saga is a sequence of local transactions across services, with compensating actions instead of a distributed transaction. This is a choreography saga: services react to each other's events with no central coordinator. The alternative is orchestration, where one service tells the others what to do.

**3. What is the compensating action here?**
When payment fails, order-service cancels the order and records the reason. Nothing was charged, so there is no refund to make. If a later step could fail after payment succeeded, the compensation would be a refund event.

**4. Why not one distributed transaction (2PC) across order and payment?**
2PC couples the services, reduces availability, and Kafka doesn't take part in it. Sagas accept eventual consistency: for a short time the order is CREATED while payment is pending.

**5. Why does payment-service have its own outbox?**
Same dual-write problem: it saves a payment row and must publish a result event. Writing both in one transaction and relaying later means a payment can't be recorded without its event being published.

**6. How do you avoid charging a customer twice?**
Three layers. The consumer is idempotent through `processed_events`. `payments.order_id` is unique, so a second payment for the same order is impossible. The service also checks for an existing payment before calling the gateway. With a real provider I would also pass an idempotency key (the orderId) to their API.

**7. What if payment-service is down?**
Events stay in Kafka. When it comes back, it processes them in order. The order stays CREATED in the meantime. In production I'd add a timeout that cancels orders stuck in CREATED too long.

**8. What if payment.completed arrives for an order that is already cancelled?**
The handler checks the current status. Only CREATED orders can change, so the event is recorded as processed and ignored. A real system would then trigger a refund.

**9. How do you handle events arriving out of order?**
All events for one order use the orderId as the Kafka key, so they go to the same partition and keep their order. The status check in the handlers is a second protection.

**10. How would you test the failure path?**
Create an order above the simulated limit (75000) and verify: the payment row is FAILED, the order is CANCELLED with a reason, and the cancellation email arrives. Unit tests cover the same cases with Mockito.

**11. What would change with a real payment provider?**
Replace `SimulatedPaymentGateway` with an implementation of `PaymentGateway`. Call the provider with an idempotency key, handle timeouts (status unknown, so check before retrying), and usually process results through the provider's webhook rather than a synchronous call.

**12. What are the weak points of this design?**
The outbox pollers are not safe with multiple instances (needs `SKIP LOCKED` or CDC with Debezium), there is no automatic DLT handling, and no timeout for stuck orders. Payment is simulated.
