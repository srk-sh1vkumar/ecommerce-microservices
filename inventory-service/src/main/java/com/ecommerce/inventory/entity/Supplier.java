package com.ecommerce.inventory.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Supplier Entity - Manages supplier information and performance
 *
 * Tracks supplier relationships, lead times, and reliability scores
 * Used for automated supplier selection in reordering
 */
@Document(collection = "suppliers")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Supplier {

    @Id
    private String id;

    /**
     * Supplier company name
     */
    private String name;

    /**
     * Primary contact email
     */
    private String contactEmail;

    /**
     * Primary contact phone
     */
    private String contactPhone;

    /**
     * Supplier physical address
     */
    private String address;

    /**
     * Average delivery time in days
     * Used for reorder point calculations
     */
    private Integer leadTimeDays;

    /**
     * Minimum order quantity required by supplier
     */
    private Integer minimumOrderQuantity;

    /**
     * Reliability score (0-100) based on historical performance
     * Factors:
     * - On-time delivery rate
     * - Order accuracy
     * - Product quality
     * - Response time
     */
    private Double reliabilityScore;

    /**
     * Preferred supplier flag
     * Preferred suppliers are selected first when reliability scores are equal
     */
    private Boolean preferred;

    /**
     * List of product IDs this supplier can provide
     */
    private List<String> productsSupplied;

    /**
     * Payment terms (e.g., "Net 30", "Net 60", "COD")
     */
    private String paymentTerms;

    /**
     * Credit limit with this supplier
     */
    private Double creditLimit;

    /**
     * Current outstanding balance
     */
    private Double outstandingBalance;

    /**
     * Supplier status (ACTIVE, INACTIVE, SUSPENDED)
     */
    private SupplierStatus status;

    /**
     * Notes about the supplier
     */
    private String notes;

    // Audit fields
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String createdBy;
    private String updatedBy;

    /**
     * Update reliability score based on delivery performance
     *
     * @param onTime Whether the delivery was on time
     */
    public void updateReliabilityScore(boolean onTime) {
        if (this.reliabilityScore == null) {
            this.reliabilityScore = onTime ? 100.0 : 50.0;
        } else {
            // Exponential moving average with 0.2 weight on new data
            double newScore = onTime ? 100.0 : 0.0;
            this.reliabilityScore = (0.8 * this.reliabilityScore) + (0.2 * newScore);
        }
    }

    /**
     * Check if supplier can fulfill the requested quantity
     *
     * @param requestedQuantity Quantity needed
     * @return true if supplier can fulfill
     */
    public boolean canFulfill(Integer requestedQuantity) {
        return requestedQuantity >= minimumOrderQuantity;
    }

    /**
     * Check if supplier has available credit
     *
     * @param orderValue Value of the order
     * @return true if within credit limit
     */
    public boolean hasAvailableCredit(Double orderValue) {
        if (creditLimit == null) {
            return true; // No credit limit set
        }
        double availableCredit = creditLimit - (outstandingBalance != null ? outstandingBalance : 0.0);
        return availableCredit >= orderValue;
    }
}
