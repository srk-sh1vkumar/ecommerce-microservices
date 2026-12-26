package com.ecommerce.product.entity;

/**
 * Type of inventory adjustment.
 */
public enum AdjustmentType {
    /**
     * Stock added from vendor/supplier (purchase order received).
     */
    RESTOCK,

    /**
     * Stock reduced due to order fulfillment.
     */
    SALE,

    /**
     * Stock reserved for pending order (not yet shipped).
     */
    RESERVE,

    /**
     * Reserved stock released (order cancelled).
     */
    RELEASE,

    /**
     * Stock damaged or lost.
     */
    DAMAGE,

    /**
     * Customer return adding stock back.
     */
    RETURN,

    /**
     * Manual adjustment by admin (count correction, etc.).
     */
    MANUAL_ADJUSTMENT,

    /**
     * Stock transfer between warehouses.
     */
    TRANSFER
}
