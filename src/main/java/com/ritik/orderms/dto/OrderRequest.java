package com.ritik.orderms.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class OrderRequest {

    @NotBlank(message = "customerId is required")
    private String customerId;

    @NotBlank(message = "productSku is required")
    private String productSku;

    @NotNull
    @Min(value = 1, message = "quantity must be at least 1")
    private Integer quantity;

    @NotNull
    @DecimalMin(value = "0.0", inclusive = false, message = "totalAmount must be positive")
    private BigDecimal totalAmount;
}
