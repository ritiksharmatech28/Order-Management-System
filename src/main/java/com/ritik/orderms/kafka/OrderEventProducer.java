package com.ritik.orderms.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderEventProducer {

    private static final String TOPIC = "order-events";

    private final KafkaTemplate<String, OrderEvent> kafkaTemplate;

    /**
     * Keying by orderId guarantees ordering per order (all events for one
     * order go to the same partition) while still spreading load across
     * partitions for different orders - same sharding approach used for the
     * VAM account-id partitioning strategy.
     */
    public void publish(OrderEvent event) {
        String key = event.getOrderId().toString();
        kafkaTemplate.send(TOPIC, key, event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("Failed to publish order event for orderId={}", event.getOrderId(), ex);
                    } else {
                        log.info("Published {} for orderId={} to partition={}",
                                event.getEventType(), event.getOrderId(),
                                result.getRecordMetadata().partition());
                    }
                });
    }
}
