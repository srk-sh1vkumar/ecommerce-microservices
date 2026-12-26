package com.ecommerce.inventory.entity;

/**
 * Supplier Status Enum
 */
public enum SupplierStatus {
    ACTIVE,      // Supplier is active and can receive orders
    INACTIVE,    // Supplier is inactive (temporarily not doing business)
    SUSPENDED    // Supplier is suspended due to performance issues
}
