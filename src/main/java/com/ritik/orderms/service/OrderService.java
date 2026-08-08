package com.ritik.orderms.service;

import com.ritik.orderms.dto.OrderRequest;
import com.ritik.orderms.dto.OrderResponse;
import com.ritik.orderms.exception.InvalidOrderStateException;
import com.ritik.orderms.exception.OrderNotFoundException;
import com.ritik.orderms.kafka.OrderEvent;
import com.ritik.orderms.kafka.OrderEventProducer;
import com.ritik.orderms.model.Order;
import com.ritik.orderms.model.OrderStatus;
import com.ritik.orderms.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderEventProducer eventProducer;

    // Defines the allowed forward transitions - prevents e.g. a DELIVERED
    // order from being silently moved back to PROCESSING via a stray API call.
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(OrderStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(OrderStatus.CREATED, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(OrderStatus.CONFIRMED, EnumSet.of(OrderStatus.PROCESSING, OrderStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(OrderStatus.PROCESSING, EnumSet.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED));
        ALLOWED_TRANSITIONS.put(OrderStatus.SHIPPED, EnumSet.of(OrderStatus.DELIVERED));
        ALLOWED_TRANSITIONS.put(OrderStatus.DELIVERED, EnumSet.noneOf(OrderStatus.class));
        ALLOWED_TRANSITIONS.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class));
    }

    @Transactional
    public OrderResponse createOrder(OrderRequest request) {
        Order order = Order.builder()
                .customerId(request.getCustomerId())
                .productSku(request.getProductSku())
                .quantity(request.getQuantity())
                .totalAmount(request.getTotalAmount())
                .status(OrderStatus.CREATED)
                .build();

        Order saved = orderRepository.save(order);
        log.info("Created order id={} for customerId={}", saved.getId(), saved.getCustomerId());

        publishEvent(saved, "ORDER_CREATED");
        return OrderResponse.from(saved);
    }

    /**
     * Cached by order id - order detail reads are far more frequent than
     * writes for a typical order (status polling, order confirmation pages),
     * so this avoids a DB round trip on the hot path. Evicted on any update.
     */
    @Cacheable(value = "orders", key = "#orderId")
    public OrderResponse getOrder(UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        return OrderResponse.from(order);
    }

    public Page<OrderResponse> getOrdersByCustomer(String customerId, Pageable pageable) {
        return orderRepository.findByCustomerId(customerId, pageable)
                .map(OrderResponse::from);
    }

    @Transactional
    @CacheEvict(value = "orders", key = "#orderId")
    public OrderResponse updateStatus(UUID orderId, OrderStatus newStatus) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.get(order.getStatus());
        if (allowed == null || !allowed.contains(newStatus)) {
            throw new InvalidOrderStateException(
                    "Cannot transition order from " + order.getStatus() + " to " + newStatus);
        }

        order.setStatus(newStatus);
        Order saved = orderRepository.save(order);
        log.info("Order id={} transitioned to {}", orderId, newStatus);

        String eventType = newStatus == OrderStatus.CANCELLED ? "ORDER_CANCELLED" : "ORDER_STATUS_CHANGED";
        publishEvent(saved, eventType);
        return OrderResponse.from(saved);
    }

    private void publishEvent(Order order, String eventType) {
        OrderEvent event = OrderEvent.builder()
                .orderId(order.getId())
                .customerId(order.getCustomerId())
                .status(order.getStatus())
                .eventTimestamp(Instant.now())
                .eventType(eventType)
                .build();
        eventProducer.publish(event);
    }
}
