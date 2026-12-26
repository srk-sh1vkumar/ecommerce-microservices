package com.ecommerce.product.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;

import java.time.LocalDateTime;

/**
 * Entity representing an inventory adjustment/transaction.
 * Maintains complete audit trail of all stock changes.
 */
@Document(collection = "inventory_adjustments")
@CompoundIndexes({
    @CompoundIndex(name = "product_timestamp_idx", def = "{'productId': 1, 'timestamp': -1}")
})
public class InventoryAdjustment {

    @Id
    private String id;

    @Indexed
    private String productId;

    private String productName; // Denormalized for faster queries

    @Indexed
    private AdjustmentType type;

    private Integer quantityBefore;

    private Integer quantityAfter;

    private Integer quantityChanged; // Positive or negative

    private String reason;

    private String notes;

    // Reference to related entity (order ID, restock PO, etc.)
    private String referenceId;

    private String referenceType; // ORDER, RESTOCK, MANUAL_ADJUSTMENT, DAMAGE, RETURN

    @Indexed
    private LocalDateTime timestamp;

    private String performedBy; // User or system that made the adjustment

    public InventoryAdjustment() {
        this.timestamp = LocalDateTime.now();
    }

    public InventoryAdjustment(String productId, String productName, AdjustmentType type,
                                Integer quantityBefore, Integer quantityAfter, String reason) {
        this();
        this.productId = productId;
        this.productName = productName;
        this.type = type;
        this.quantityBefore = quantityBefore;
        this.quantityAfter = quantityAfter;
        this.quantityChanged = quantityAfter - quantityBefore;
        this.reason = reason;
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public AdjustmentType getType() {
        return type;
    }

    public void setType(AdjustmentType type) {
        this.type = type;
    }

    public Integer getQuantityBefore() {
        return quantityBefore;
    }

    public void setQuantityBefore(Integer quantityBefore) {
        this.quantityBefore = quantityBefore;
    }

    public Integer getQuantityAfter() {
        return quantityAfter;
    }

    public void setQuantityAfter(Integer quantityAfter) {
        this.quantityAfter = quantityAfter;
        this.quantityChanged = quantityAfter - (quantityBefore != null ? quantityBefore : 0);
    }

    public Integer getQuantityChanged() {
        return quantityChanged;
    }

    public void setQuantityChanged(Integer quantityChanged) {
        this.quantityChanged = quantityChanged;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(String referenceId) {
        this.referenceId = referenceId;
    }

    public String getReferenceType() {
        return referenceType;
    }

    public void setReferenceType(String referenceType) {
        this.referenceType = referenceType;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getPerformedBy() {
        return performedBy;
    }

    public void setPerformedBy(String performedBy) {
        this.performedBy = performedBy;
    }
}
