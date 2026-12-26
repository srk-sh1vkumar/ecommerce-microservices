package com.ecommerce.product.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

/**
 * Entity representing a product vendor/supplier.
 * Manages supplier information for inventory reordering.
 */
@Document(collection = "vendors")
public class Vendor {

    @Id
    private String id;

    @NotBlank(message = "Vendor name is required")
    @Size(min = 2, max = 100, message = "Vendor name must be between 2 and 100 characters")
    @Indexed(unique = true)
    private String name;

    @NotBlank(message = "Contact person is required")
    private String contactPerson;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Indexed
    private String email;

    @Pattern(regexp = "^\\+?[1-9]\\d{1,14}$", message = "Invalid phone number format")
    private String phone;

    private String address;

    private String city;

    private String state;

    private String zipCode;

    private String country;

    // Business details
    private String taxId;

    private String website;

    // Payment terms (e.g., "Net 30", "Net 60", "COD")
    private String paymentTerms;

    // Delivery lead time in days
    @Min(value = 0, message = "Lead time cannot be negative")
    private Integer leadTimeDays;

    // Minimum order quantity
    @Min(value = 1, message = "Minimum order quantity must be at least 1")
    private Integer minimumOrderQuantity;

    @Indexed
    private VendorStatus status; // ACTIVE, INACTIVE, SUSPENDED

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    // Performance metrics
    private Double reliabilityScore; // 0.0 to 5.0

    private Integer totalOrders;

    private Integer successfulDeliveries;

    public Vendor() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        this.status = VendorStatus.ACTIVE;
        this.leadTimeDays = 7; // Default 7 days
        this.minimumOrderQuantity = 1;
        this.totalOrders = 0;
        this.successfulDeliveries = 0;
        this.reliabilityScore = 5.0;
    }

    public Vendor(String name, String contactPerson, String email, String phone) {
        this();
        this.name = name;
        this.contactPerson = contactPerson;
        this.email = email;
        this.phone = phone;
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public void setContactPerson(String contactPerson) {
        this.contactPerson = contactPerson;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getZipCode() {
        return zipCode;
    }

    public void setZipCode(String zipCode) {
        this.zipCode = zipCode;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getTaxId() {
        return taxId;
    }

    public void setTaxId(String taxId) {
        this.taxId = taxId;
    }

    public String getWebsite() {
        return website;
    }

    public void setWebsite(String website) {
        this.website = website;
    }

    public String getPaymentTerms() {
        return paymentTerms;
    }

    public void setPaymentTerms(String paymentTerms) {
        this.paymentTerms = paymentTerms;
    }

    public Integer getLeadTimeDays() {
        return leadTimeDays;
    }

    public void setLeadTimeDays(Integer leadTimeDays) {
        this.leadTimeDays = leadTimeDays;
    }

    public Integer getMinimumOrderQuantity() {
        return minimumOrderQuantity;
    }

    public void setMinimumOrderQuantity(Integer minimumOrderQuantity) {
        this.minimumOrderQuantity = minimumOrderQuantity;
    }

    public VendorStatus getStatus() {
        return status;
    }

    public void setStatus(VendorStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Double getReliabilityScore() {
        return reliabilityScore;
    }

    public void setReliabilityScore(Double reliabilityScore) {
        this.reliabilityScore = reliabilityScore;
    }

    public Integer getTotalOrders() {
        return totalOrders;
    }

    public void setTotalOrders(Integer totalOrders) {
        this.totalOrders = totalOrders;
    }

    public Integer getSuccessfulDeliveries() {
        return successfulDeliveries;
    }

    public void setSuccessfulDeliveries(Integer successfulDeliveries) {
        this.successfulDeliveries = successfulDeliveries;
    }

    /**
     * Update vendor performance metrics.
     */
    public void recordOrder() {
        this.totalOrders++;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Record successful delivery.
     */
    public void recordSuccessfulDelivery() {
        this.successfulDeliveries++;
        updateReliabilityScore();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Calculate reliability score based on delivery success rate.
     */
    private void updateReliabilityScore() {
        if (totalOrders > 0) {
            double successRate = (double) successfulDeliveries / totalOrders;
            this.reliabilityScore = successRate * 5.0; // Scale to 0-5
        }
    }

    /**
     * Activate vendor.
     */
    public void activate() {
        this.status = VendorStatus.ACTIVE;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Suspend vendor.
     */
    public void suspend() {
        this.status = VendorStatus.SUSPENDED;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Deactivate vendor.
     */
    public void deactivate() {
        this.status = VendorStatus.INACTIVE;
        this.updatedAt = LocalDateTime.now();
    }
}
