package com.ecommerce.inventory.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Response DTO for low stock alerts
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LowStockResponse {
    private Integer totalLowStockItems;
    private Integer criticalStockItems;
    private Integer outOfStockItems;
    private List<LowStockItem> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LowStockItem {
        private String productId;
        private Integer currentStock;
        private Integer minimumStock;
        private Integer reorderPoint;
        private String status; // LOW_STOCK, CRITICAL_STOCK, OUT_OF_STOCK
        private Boolean autoReorderEnabled;
        private String supplierId;
    }
}
