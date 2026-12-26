package com.ecommerce.inventory.entity;

/**
 * Purchase Order Status Enum
 */
public enum OrderStatus {
    PENDING,      // Awaiting approval
    APPROVED,     // Approved, ready to send to supplier
    ORDERED,      // Sent to supplier, awaiting delivery
    RECEIVED,     // Delivered and stock updated
    CANCELLED     // Order cancelled
}
