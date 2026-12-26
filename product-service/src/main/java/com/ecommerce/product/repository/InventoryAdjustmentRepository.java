package com.ecommerce.product.repository;

import com.ecommerce.product.entity.AdjustmentType;
import com.ecommerce.product.entity.InventoryAdjustment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for managing inventory adjustments/transactions.
 */
@Repository
public interface InventoryAdjustmentRepository extends MongoRepository<InventoryAdjustment, String> {

    /**
     * Find all adjustments for a product.
     *
     * @param productId Product ID
     * @param pageable Pagination
     * @return Page of adjustments
     */
    Page<InventoryAdjustment> findByProductIdOrderByTimestampDesc(String productId, Pageable pageable);

    /**
     * Find adjustments by type.
     *
     * @param type Adjustment type
     * @param pageable Pagination
     * @return Page of adjustments
     */
    Page<InventoryAdjustment> findByType(AdjustmentType type, Pageable pageable);

    /**
     * Find adjustments within a date range.
     *
     * @param startDate Start date
     * @param endDate End date
     * @param pageable Pagination
     * @return Page of adjustments
     */
    Page<InventoryAdjustment> findByTimestampBetween(LocalDateTime startDate, LocalDateTime endDate, Pageable pageable);

    /**
     * Find adjustments for a product within a date range.
     *
     * @param productId Product ID
     * @param startDate Start date
     * @param endDate End date
     * @return List of adjustments
     */
    List<InventoryAdjustment> findByProductIdAndTimestampBetween(String productId, LocalDateTime startDate, LocalDateTime endDate);

    /**
     * Find adjustments by reference.
     *
     * @param referenceId Reference ID (order ID, etc.)
     * @return List of adjustments
     */
    List<InventoryAdjustment> findByReferenceId(String referenceId);

    /**
     * Count adjustments for a product.
     *
     * @param productId Product ID
     * @return Count of adjustments
     */
    long countByProductId(String productId);
}
