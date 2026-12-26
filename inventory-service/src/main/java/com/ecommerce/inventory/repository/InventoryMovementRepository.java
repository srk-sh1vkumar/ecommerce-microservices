package com.ecommerce.inventory.repository;

import com.ecommerce.inventory.entity.InventoryMovement;
import com.ecommerce.inventory.entity.MovementType;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for InventoryMovement entity (audit trail)
 */
@Repository
public interface InventoryMovementRepository extends MongoRepository<InventoryMovement, String> {

    /**
     * Find all movements for a specific product
     */
    List<InventoryMovement> findByProductIdOrderByTimestampDesc(String productId);

    /**
     * Find movements for a product within a time range
     */
    List<InventoryMovement> findByProductIdAndTimestampBetweenOrderByTimestampDesc(
            String productId, LocalDateTime from, LocalDateTime to);

    /**
     * Find movements by type
     */
    List<InventoryMovement> findByMovementTypeOrderByTimestampDesc(MovementType movementType);

    /**
     * Find movements by reference ID (e.g., all movements for an order)
     */
    List<InventoryMovement> findByReferenceIdOrderByTimestampDesc(String referenceId);

    /**
     * Find recent movements (for dashboard)
     */
    List<InventoryMovement> findTop50ByOrderByTimestampDesc();

    /**
     * Count movements for a product in a time range (for turnover rate calculation)
     */
    long countByProductIdAndMovementTypeAndTimestampBetween(
            String productId, MovementType movementType, LocalDateTime from, LocalDateTime to);
}
