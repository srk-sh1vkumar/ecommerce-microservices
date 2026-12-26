package com.ecommerce.inventory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for reserving stock during checkout
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockReservationRequest {

    @NotBlank(message = "Product ID is required")
    private String productId;

    @Min(value = 1, message = "Quantity must be at least 1")
    private Integer quantity;

    private String orderId; // Optional: for tracking purposes

    private String userId; // Optional: for audit trail
}
