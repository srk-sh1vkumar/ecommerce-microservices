package com.ecommerce.inventory.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * InventoryItem Entity - Core inventory tracking document
 *
 * Tracks real-time stock levels, reservations, and reorder automation
 * Indexed for performance on productId queries
 */
@Document(collection = "inventory_items")
@CompoundIndex(name = "product_idx", def = "{'productId': 1}")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryItem {

    @Id
    private String id;

    /**
     * Reference to product-service product ID
     * Unique constraint ensures one inventory record per product
     */
    @Indexed(unique = true)
    private String productId;

    /**
     * Current available stock (not reserved)
     */
    private Integer quantity;

    /**
     * Stock reserved for pending orders/checkouts
     * Reserved stock is unavailable for new orders until released or confirmed
     */
    private Integer reservedQuantity;

    /**
     * Threshold that triggers automatic reorder
     * Calculated based on: (daily_velocity * lead_time_days) + safety_stock
     */
    private Integer reorderPoint;

    /**
     * How much to order when reorder is triggered
     * Calculated as: maximum_stock - current_available_stock
     */
    private Integer reorderQuantity;

    /**
     * Minimum safety stock level to maintain
     */
    private Integer minimumStock;

    /**
     * Maximum storage capacity for this product
     */
    private Integer maximumStock;

    /**
     * Primary supplier ID
     */
    private String supplierId;

    /**
     * Alternative suppliers (fallback options)
     */
    private List<String> alternativeSupplierIds;

    /**
     * Last time stock was replenished
     */
    private LocalDateTime lastRestockDate;

    /**
     * Average supplier lead time in days
     */
    private Integer leadTimeDays;

    // Calculated fields (computed at runtime)

    /**
     * Available stock = quantity - reservedQuantity
     * This is the actual stock available for new orders
     */
    public Integer getAvailableStock() {
        return (quantity != null ? quantity : 0) - (reservedQuantity != null ? reservedQuantity : 0);
    }

    /**
     * Stock turnover rate (units sold per day)
     * Calculated by analytics service
     */
    private Double stockTurnoverRate;

    /**
     * Predicted next reorder date based on current velocity
     */
    private LocalDate nextReorderDate;

    /**
     * Check if stock is low (below reorder point)
     */
    public boolean isLowStock() {
        return getAvailableStock() <= reorderPoint;
    }

    /**
     * Check if stock is critical (below minimum stock)
     */
    public boolean isCriticalStock() {
        return getAvailableStock() <= minimumStock;
    }

    /**
     * Check if out of stock
     */
    public boolean isOutOfStock() {
        return getAvailableStock() <= 0;
    }

    /**
     * Check if reorder is needed
     */
    public boolean needsReorder() {
        return isLowStock() && !isOutOfStock();
    }

    // Audit fields
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String createdBy;
    private String updatedBy;
}
