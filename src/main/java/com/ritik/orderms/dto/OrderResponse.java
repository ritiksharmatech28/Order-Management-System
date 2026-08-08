package com.ritik.orderms.dto;

import com.ritik.orderms.model.Order;
import com.ritik.orderms.model.OrderStatus;
import lombok.Builder;
import lombok.Value;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Implements Serializable so this DTO (not the JPA entity) is what gets
 * cached in Redis - keeps the cache decoupled from persistence-layer changes.
 */
@Value
@Builder
public class OrderResponse implements Serializable {
    UUID id;
    String customerId;
    String productSku;
    Integer quantity;
    BigDecimal totalAmount;
    OrderStatus status;
    Instant createdAt;
    Instant updatedAt;

    public static OrderResponse from(Order order) {
        return OrderResponse.builder()
                .id(order.getId())
                .customerId(order.getCustomerId())
                .productSku(order.getProductSku())
                .quantity(order.getQuantity())
                .totalAmount(order.getTotalAmount())
                .status(order.getStatus())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }
}
