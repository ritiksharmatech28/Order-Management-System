package com.ritik.orderms.kafka;

import com.ritik.orderms.model.OrderStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * Published to the "order-events" topic on every state change.
 * Keyed by orderId when produced, so all events for a given order land on the
 * same partition and are consumed in order.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderEvent implements Serializable {
    private UUID orderId;
    private String customerId;
    private OrderStatus status;
    private Instant eventTimestamp;
    private String eventType; // ORDER_CREATED, ORDER_STATUS_CHANGED, ORDER_CANCELLED
}
