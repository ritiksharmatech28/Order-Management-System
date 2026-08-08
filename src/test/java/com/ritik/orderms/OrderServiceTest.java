package com.ritik.orderms;

import com.ritik.orderms.dto.OrderRequest;
import com.ritik.orderms.dto.OrderResponse;
import com.ritik.orderms.exception.InvalidOrderStateException;
import com.ritik.orderms.exception.OrderNotFoundException;
import com.ritik.orderms.kafka.OrderEventProducer;
import com.ritik.orderms.model.Order;
import com.ritik.orderms.model.OrderStatus;
import com.ritik.orderms.repository.OrderRepository;
import com.ritik.orderms.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderEventProducer eventProducer;

    @InjectMocks
    private OrderService orderService;

    private Order sampleOrder;

    @BeforeEach
    void setUp() {
        sampleOrder = Order.builder()
                .id(UUID.randomUUID())
                .customerId("CUST-001")
                .productSku("SKU-123")
                .quantity(2)
                .totalAmount(new BigDecimal("499.99"))
                .status(OrderStatus.CREATED)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    @Test
    void createOrder_savesOrderAndPublishesEvent() {
        OrderRequest request = new OrderRequest();
        request.setCustomerId("CUST-001");
        request.setProductSku("SKU-123");
        request.setQuantity(2);
        request.setTotalAmount(new BigDecimal("499.99"));

        when(orderRepository.save(any(Order.class))).thenReturn(sampleOrder);

        OrderResponse response = orderService.createOrder(request);

        assertThat(response.getCustomerId()).isEqualTo("CUST-001");
        assertThat(response.getStatus()).isEqualTo(OrderStatus.CREATED);
        verify(eventProducer, times(1)).publish(any());
    }

    @Test
    void getOrder_throwsWhenNotFound() {
        UUID missingId = UUID.randomUUID();
        when(orderRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrder(missingId))
                .isInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void updateStatus_rejectsInvalidTransition() {
        sampleOrder.setStatus(OrderStatus.DELIVERED);
        when(orderRepository.findById(sampleOrder.getId())).thenReturn(Optional.of(sampleOrder));

        assertThatThrownBy(() -> orderService.updateStatus(sampleOrder.getId(), OrderStatus.PROCESSING))
                .isInstanceOf(InvalidOrderStateException.class);

        verify(orderRepository, never()).save(any());
    }

    @Test
    void updateStatus_allowsValidTransitionAndPublishesEvent() {
        when(orderRepository.findById(sampleOrder.getId())).thenReturn(Optional.of(sampleOrder));
        when(orderRepository.save(any(Order.class))).thenReturn(sampleOrder);

        orderService.updateStatus(sampleOrder.getId(), OrderStatus.CONFIRMED);

        verify(orderRepository, times(1)).save(any(Order.class));
        verify(eventProducer, times(1)).publish(any());
    }
}
