package com.ecommerce.inventory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Response DTO for inventory information
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryResponse {
    private String productId;
    private Integer quantity;
    private Integer reservedQuantity;
    private Integer availableQuantity;
    private Integer reorderPoint;
    private Integer reorderQuantity;
    private Integer minimumStock;
    private Integer maximumStock;
    private String supplierId;
    private LocalDateTime lastRestockDate;
    private Integer leadTimeDays;
    private String status; // IN_STOCK, LOW_STOCK, CRITICAL_STOCK, OUT_OF_STOCK

    public static InventoryResponse fromEntity(com.ecommerce.inventory.entity.InventoryItem item) {
        int available = item.getQuantity() - item.getReservedQuantity();
        String status = determineStatus(available, item.getMinimumStock());

        return new InventoryResponse(
            item.getProductId(),
            item.getQuantity(),
            item.getReservedQuantity(),
            available,
            item.getReorderPoint(),
            item.getReorderQuantity(),
            item.getMinimumStock(),
            item.getMaximumStock(),
            item.getSupplierId(),
            item.getLastRestockDate(),
            item.getLeadTimeDays(),
            status
        );
    }

    private static String determineStatus(int available, int minimum) {
        if (available <= 0) return "OUT_OF_STOCK";
        if (available <= minimum * 0.1) return "CRITICAL_STOCK";
        if (available <= minimum * 0.2) return "LOW_STOCK";
        return "IN_STOCK";
    }
}
