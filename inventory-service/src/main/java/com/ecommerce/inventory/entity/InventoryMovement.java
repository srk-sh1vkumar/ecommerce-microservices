package com.ecommerce.inventory.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * InventoryMovement Entity - Complete audit trail of all inventory changes
 *
 * Tracks every stock movement for compliance, analytics, and debugging
 * Indexed for efficient queries by product and timestamp
 */
@Document(collection = "inventory_movements")
@CompoundIndex(name = "product_time_idx", def = "{'productId': 1, 'timestamp': -1}")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InventoryMovement {

    @Id
    private String id;

    /**
     * Product ID this movement relates to
     */
    private String productId;

    /**
     * Type of movement
     */
    private MovementType movementType;

    /**
     * Quantity change (positive for increases, negative for decreases)
     */
    private Integer quantity;

    /**
     * Stock level before the movement
     */
    private Integer previousStock;

    /**
     * Stock level after the movement
     */
    private Integer newStock;

    /**
     * When the movement occurred
     */
    private LocalDateTime timestamp;

    /**
     * Reason/description for the movement
     */
    private String reason;

    /**
     * Reference ID (e.g., Order ID, Purchase Order ID, Adjustment ID)
     */
    private String referenceId;

    /**
     * Reference type (e.g., "ORDER", "PURCHASE_ORDER", "MANUAL_ADJUSTMENT")
     */
    private String referenceType;

    /**
     * Who initiated the movement (user ID or "SYSTEM")
     */
    private String userId;

    /**
     * Additional metadata as JSON string
     */
    private String metadata;

    /**
     * Location/warehouse (for multi-location inventory)
     */
    private String location;

    /**
     * Create a movement record for a sale
     */
    public static InventoryMovement forSale(String productId, Integer quantity,
                                           Integer previousStock, String orderId, String userId) {
        InventoryMovement movement = new InventoryMovement();
        movement.setProductId(productId);
        movement.setMovementType(MovementType.SALE);
        movement.setQuantity(-quantity);  // Negative for outgoing
        movement.setPreviousStock(previousStock);
        movement.setNewStock(previousStock - quantity);
        movement.setTimestamp(LocalDateTime.now());
        movement.setReason("Product sold via order");
        movement.setReferenceId(orderId);
        movement.setReferenceType("ORDER");
        movement.setUserId(userId);
        return movement;
    }

    /**
     * Create a movement record for restocking
     */
    public static InventoryMovement forRestock(String productId, Integer quantity,
                                               Integer previousStock, String purchaseOrderId, String userId) {
        InventoryMovement movement = new InventoryMovement();
        movement.setProductId(productId);
        movement.setMovementType(MovementType.RESTOCK);
        movement.setQuantity(quantity);  // Positive for incoming
        movement.setPreviousStock(previousStock);
        movement.setNewStock(previousStock + quantity);
        movement.setTimestamp(LocalDateTime.now());
        movement.setReason("Stock replenished from supplier");
        movement.setReferenceId(purchaseOrderId);
        movement.setReferenceType("PURCHASE_ORDER");
        movement.setUserId(userId);
        return movement;
    }

    /**
     * Create a movement record for manual adjustment
     */
    public static InventoryMovement forAdjustment(String productId, Integer quantity,
                                                  Integer previousStock, String reason, String userId) {
        InventoryMovement movement = new InventoryMovement();
        movement.setProductId(productId);
        movement.setMovementType(MovementType.ADJUSTMENT);
        movement.setQuantity(quantity);
        movement.setPreviousStock(previousStock);
        movement.setNewStock(previousStock + quantity);
        movement.setTimestamp(LocalDateTime.now());
        movement.setReason(reason);
        movement.setReferenceType("MANUAL_ADJUSTMENT");
        movement.setUserId(userId);
        return movement;
    }

    /**
     * Create a movement record for stock reservation
     */
    public static InventoryMovement forReservation(String productId, Integer quantity,
                                                   Integer previousStock, String orderId, String userId) {
        InventoryMovement movement = new InventoryMovement();
        movement.setProductId(productId);
        movement.setMovementType(MovementType.RESERVATION);
        movement.setQuantity(quantity);  // Track reservation amount
        movement.setPreviousStock(previousStock);
        movement.setNewStock(previousStock);  // Available stock doesn't change yet
        movement.setTimestamp(LocalDateTime.now());
        movement.setReason("Stock reserved for checkout");
        movement.setReferenceId(orderId);
        movement.setReferenceType("ORDER");
        movement.setUserId(userId);
        return movement;
    }

    /**
     * Create a movement record for releasing reservation
     */
    public static InventoryMovement forRelease(String productId, Integer quantity,
                                               Integer previousStock, String orderId, String userId) {
        InventoryMovement movement = new InventoryMovement();
        movement.setProductId(productId);
        movement.setMovementType(MovementType.RELEASE);
        movement.setQuantity(quantity);  // Track released amount
        movement.setPreviousStock(previousStock);
        movement.setNewStock(previousStock);  // Available stock restored
        movement.setTimestamp(LocalDateTime.now());
        movement.setReason("Reservation released (order cancelled)");
        movement.setReferenceId(orderId);
        movement.setReferenceType("ORDER");
        movement.setUserId(userId);
        return movement;
    }

    /**
     * Create a movement record for customer return
     */
    public static InventoryMovement forReturn(String productId, Integer quantity,
                                              Integer previousStock, String orderId, String userId) {
        InventoryMovement movement = new InventoryMovement();
        movement.setProductId(productId);
        movement.setMovementType(MovementType.RETURN);
        movement.setQuantity(quantity);  // Positive for incoming
        movement.setPreviousStock(previousStock);
        movement.setNewStock(previousStock + quantity);
        movement.setTimestamp(LocalDateTime.now());
        movement.setReason("Customer return");
        movement.setReferenceId(orderId);
        movement.setReferenceType("ORDER");
        movement.setUserId(userId);
        return movement;
    }
}
