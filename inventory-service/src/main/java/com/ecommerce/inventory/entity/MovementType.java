package com.ecommerce.inventory.entity;

/**
 * Inventory Movement Type Enum
 *
 * Tracks all possible types of inventory movements for audit trail
 */
public enum MovementType {
    SALE,           // Order placed (stock decreases)
    RESTOCK,        // Purchase order received (stock increases)
    ADJUSTMENT,     // Manual stock correction (can be + or -)
    RETURN,         // Customer return (stock increases)
    RESERVATION,    // Stock reserved for checkout (available stock decreases)
    RELEASE         // Reservation released due to cancelled order (available stock increases)
}
