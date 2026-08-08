package com.ritik.orderms.kafka;

import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Downstream consumer group - simulates a notification/analytics service
 * reacting to order events. In a real system this would be a separate
 * microservice; kept here so the whole event flow is demonstrable end-to-end.
 *
 * Retry + dead-letter handling is configured via DefaultErrorHandler in
 * KafkaConsumerConfig, so a poison-pill message doesn't block the partition.
 */
@Component
@Slf4j
public class OrderEventConsumer {

    @KafkaListener(topics = "order-events", groupId = "order-notification-service")
    public void onOrderEvent(OrderEvent event) {
        log.info("Consumed event={} orderId={} status={} at={}",
                event.getEventType(), event.getOrderId(), event.getStatus(), event.getEventTimestamp());

        // Placeholder for real downstream work, e.g.:
        // - send confirmation email/SMS
        // - update a read-optimized analytics table
        // - trigger warehouse/fulfillment workflow
    }
}
