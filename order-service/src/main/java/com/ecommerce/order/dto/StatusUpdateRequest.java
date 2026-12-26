package com.ecommerce.order.dto;

import com.ecommerce.order.entity.OrderStatus;

/**
 * DTO for updating order status.
 */
public class StatusUpdateRequest {

    private OrderStatus newStatus;
    private String notes;
    private String trackingNumber;
    private String carrier;
    private String location;
    private String updatedBy;

    public StatusUpdateRequest() {}

    public StatusUpdateRequest(OrderStatus newStatus) {
        this.newStatus = newStatus;
    }

    public StatusUpdateRequest(OrderStatus newStatus, String notes) {
        this.newStatus = newStatus;
        this.notes = notes;
    }

    // Getters and Setters

    public OrderStatus getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(OrderStatus newStatus) {
        this.newStatus = newStatus;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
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

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }
}
