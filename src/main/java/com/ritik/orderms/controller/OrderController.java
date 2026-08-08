package com.ritik.orderms.controller;

import com.ritik.orderms.dto.OrderRequest;
import com.ritik.orderms.dto.OrderResponse;
import com.ritik.orderms.model.OrderStatus;
import com.ritik.orderms.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Order lifecycle management API")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @Operation(summary = "Create a new order and publish an ORDER_CREATED event")
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody OrderRequest request) {
        OrderResponse response = orderService.createOrder(request);
        return ResponseEntity.created(URI.create("/api/v1/orders/" + response.getId())).body(response);
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Fetch a single order by id (Redis-cached)")
    public ResponseEntity<OrderResponse> getOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(orderService.getOrder(orderId));
    }

    @GetMapping
    @Operation(summary = "Paginated order history for a customer")
    public ResponseEntity<Page<OrderResponse>> getOrdersByCustomer(
            @RequestParam String customerId,
            Pageable pageable) {
        return ResponseEntity.ok(orderService.getOrdersByCustomer(customerId, pageable));
    }

    @PatchMapping("/{orderId}/status")
    @Operation(summary = "Transition an order to a new status (validated against allowed state machine)")
    public ResponseEntity<OrderResponse> updateStatus(
            @PathVariable UUID orderId,
            @RequestParam OrderStatus status) {
        return ResponseEntity.ok(orderService.updateStatus(orderId, status));
    }

    @DeleteMapping("/{orderId}")
    @Operation(summary = "Cancel an order (shortcut for status=CANCELLED)")
    public ResponseEntity<OrderResponse> cancelOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(orderService.updateStatus(orderId, OrderStatus.CANCELLED));
    }
}
