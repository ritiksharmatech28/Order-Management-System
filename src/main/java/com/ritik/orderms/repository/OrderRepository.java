package com.ritik.orderms.repository;

import com.ritik.orderms.model.Order;
import com.ritik.orderms.model.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    // Paged lookup backs the customer order-history endpoint; avoids loading
    // an unbounded result set for customers with a long order history.
    Page<Order> findByCustomerId(String customerId, Pageable pageable);

    List<Order> findByStatus(OrderStatus status);
}
