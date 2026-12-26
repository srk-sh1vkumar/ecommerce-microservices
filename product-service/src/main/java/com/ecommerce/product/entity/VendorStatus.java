package com.ecommerce.product.entity;

/**
 * Status of a vendor/supplier.
 */
public enum VendorStatus {
    /**
     * Vendor is active and can receive orders.
     */
    ACTIVE,

    /**
     * Vendor is temporarily suspended (quality issues, payment disputes, etc.).
     */
    SUSPENDED,

    /**
     * Vendor is permanently inactive (no longer in business, contract ended, etc.).
     */
    INACTIVE
}
