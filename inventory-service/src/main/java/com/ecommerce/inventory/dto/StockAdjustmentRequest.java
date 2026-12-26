package com.ecommerce.inventory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTO for manual stock adjustment
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StockAdjustmentRequest {

    @NotBlank(message = "Product ID is required")
    private String productId;

    @NotNull(message = "Quantity is required")
    private Integer quantity; // Can be positive (add) or negative (remove)

    @NotBlank(message = "Reason is required")
    private String reason; // SALE, RESTOCK, ADJUSTMENT, RETURN, DAMAGE, THEFT

    private String userId; // Admin performing the adjustment
}
