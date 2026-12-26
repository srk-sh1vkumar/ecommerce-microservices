package com.ecommerce.order.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;

import java.time.LocalDateTime;

/**
 * Tracks the complete timeline of order status changes.
 * Used for order tracking and delivery estimation.
 */
@Document(collection = "order_status_history")
@CompoundIndexes({
    @CompoundIndex(name = "order_timestamp_idx", def = "{'orderId': 1, 'timestamp': -1}")
})
public class OrderStatusHistory {

    @Id
    private String id;

    @Indexed
    private String orderId;

    private OrderStatus status;

    private OrderStatus previousStatus;

    @Indexed
    private LocalDateTime timestamp;

    private String notes;

    private String location; // Shipping location for SHIPPED status

    private String trackingNumber; // Carrier tracking number

    private String carrier; // FedEx, UPS, USPS, etc.

    private LocalDateTime estimatedDeliveryDate;

    private String updatedBy; // System or admin user email

    public OrderStatusHistory() {
        this.timestamp = LocalDateTime.now();
    }

    public OrderStatusHistory(String orderId, OrderStatus status, OrderStatus previousStatus) {
        this.orderId = orderId;
        this.status = status;
        this.previousStatus = previousStatus;
        this.timestamp = LocalDateTime.now();
        this.updatedBy = "SYSTEM";
    }

    public OrderStatusHistory(String orderId, OrderStatus status, OrderStatus previousStatus, String notes) {
        this(orderId, status, previousStatus);
        this.notes = notes;
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(String orderId) {
        this.orderId = orderId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public OrderStatus getPreviousStatus() {
        return previousStatus;
    }

    public void setPreviousStatus(OrderStatus previousStatus) {
        this.previousStatus = previousStatus;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public void setTrackingNumber(String trackingNumber) {
        this.trackingNumber = trackingNumber;
    }

    public String getCarrier() {
        return carrier;
    }

    public void setCarrier(String carrier) {
        this.carrier = carrier;
    }

    public LocalDateTime getEstimatedDeliveryDate() {
        return estimatedDeliveryDate;
    }

    public void setEstimatedDeliveryDate(LocalDateTime estimatedDeliveryDate) {
        this.estimatedDeliveryDate = estimatedDeliveryDate;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }
}
