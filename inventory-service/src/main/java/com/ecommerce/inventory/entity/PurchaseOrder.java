package com.ecommerce.inventory.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/**
 * PurchaseOrder Entity - Tracks orders to suppliers
 *
 * Manages the complete purchase order lifecycle from creation to delivery
 * Indexed for efficient querying by supplier and status
 */
@Document(collection = "purchase_orders")
@CompoundIndex(name = "supplier_status_idx", def = "{'supplierId': 1, 'status': 1}")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseOrder {

    @Id
    private String id;

    /**
     * Purchase order number (format: PO-YYYYMMDD-XXXXX)
     */
    private String orderNumber;

    /**
     * Reference to supplier
     */
    private String supplierId;

    /**
     * Supplier name (denormalized for convenience)
     */
    private String supplierName;

    /**
     * List of items in this purchase order
     */
    private List<OrderItem> items;

    /**
     * Current status of the purchase order
     */
    private OrderStatus status;

    /**
     * Total cost of the order
     */
    private Double totalCost;

    /**
     * When the order was created
     */
    private LocalDateTime createdDate;

    /**
     * Expected delivery date based on supplier lead time
     */
    private LocalDateTime expectedDeliveryDate;

    /**
     * Actual delivery date (null until received)
     */
    private LocalDateTime actualDeliveryDate;

    /**
     * Who created the order (AUTO for automated, or admin username)
     */
    private String createdBy;

    /**
     * Who approved the order (null for auto-approved)
     */
    private String approvedBy;

    /**
     * When the order was approved
     */
    private LocalDateTime approvedDate;

    /**
     * Who received the order
     */
    private String receivedBy;

    /**
     * Additional notes about the order
     */
    private String notes;

    /**
     * Shipping address
     */
    private String shippingAddress;

    /**
     * Tracking number (if available)
     */
    private String trackingNumber;

    // Audit fields
    private LocalDateTime updatedAt;
    private String updatedBy;

    /**
     * Calculate total cost from items
     */
    public void calculateTotalCost() {
        if (items != null && !items.isEmpty()) {
            this.totalCost = items.stream()
                    .mapToDouble(item -> item.getQuantity() * item.getUnitCost())
                    .sum();
        } else {
            this.totalCost = 0.0;
        }
    }

    /**
     * Check if order is overdue
     */
    public boolean isOverdue() {
        if (expectedDeliveryDate == null || status == OrderStatus.RECEIVED || status == OrderStatus.CANCELLED) {
            return false;
        }
        return LocalDateTime.now().isAfter(expectedDeliveryDate);
    }

    /**
     * Check if order can be cancelled
     */
    public boolean canBeCancelled() {
        return status == OrderStatus.PENDING || status == OrderStatus.APPROVED;
    }

    /**
     * Inner class representing an item in the purchase order
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderItem {
        /**
         * Product ID
         */
        private String productId;

        /**
         * Product name (denormalized)
         */
        private String productName;

        /**
         * Quantity ordered
         */
        private Integer quantity;

        /**
         * Unit cost from supplier
         */
        private Double unitCost;

        /**
         * Quantity actually received (may differ from ordered)
         */
        private Integer receivedQuantity;

        /**
         * Notes about this item (e.g., damaged, incorrect, etc.)
         */
        private String notes;

        /**
         * Get line total, or null while the supplier's price is unknown
         */
        public Double getLineTotal() {
            return quantity != null && unitCost != null ? quantity * unitCost : null;
        }
    }
}
