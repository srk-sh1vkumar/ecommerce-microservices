package com.ecommerce.inventory.repository;

import com.ecommerce.inventory.entity.InventoryItem;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for InventoryItem entity
 *
 * Provides CRUD operations and custom queries for inventory management
 */
@Repository
public interface InventoryItemRepository extends MongoRepository<InventoryItem, String> {

    /**
     * Find inventory by product ID
     *
     * @param productId Product ID
     * @return Optional containing the inventory item if found
     */
    Optional<InventoryItem> findByProductId(String productId);

    /**
     * Find all items with low stock (available stock <= reorder point)
     *
     * Uses custom query with $expr to compare calculated available stock
     *
     * @return List of low stock items
     */
    @Query("{ $expr: { $lte: [ { $subtract: [ '$quantity', '$reservedQuantity' ] }, '$reorderPoint' ] } }")
    List<InventoryItem> findLowStockItems();

    /**
     * Find all items with critical stock (available stock <= minimum stock)
     *
     * @return List of critical stock items
     */
    @Query("{ $expr: { $lte: [ { $subtract: [ '$quantity', '$reservedQuantity' ] }, '$minimumStock' ] } }")
    List<InventoryItem> findCriticalStockItems();

    /**
     * Find all out of stock items (available stock <= 0)
     *
     * @return List of out of stock items
     */
    @Query("{ $expr: { $lte: [ { $subtract: [ '$quantity', '$reservedQuantity' ] }, 0 ] } }")
    List<InventoryItem> findOutOfStockItems();

    /**
     * Find all items by supplier ID
     *
     * @param supplierId Supplier ID
     * @return List of inventory items from this supplier
     */
    List<InventoryItem> findBySupplierId(String supplierId);

    /**
     * Find all items that need reorder
     * (low stock but not completely out of stock)
     *
     * @return List of items needing reorder
     */
    @Query("{ $expr: { $and: [ " +
           "{ $lte: [ { $subtract: [ '$quantity', '$reservedQuantity' ] }, '$reorderPoint' ] }, " +
           "{ $gt: [ { $subtract: [ '$quantity', '$reservedQuantity' ] }, 0 ] } " +
           "] } }")
    List<InventoryItem> findItemsNeedingReorder();

    /**
     * Check if product exists in inventory
     *
     * @param productId Product ID
     * @return true if exists
     */
    boolean existsByProductId(String productId);

    /**
     * Delete inventory by product ID
     *
     * @param productId Product ID
     */
    void deleteByProductId(String productId);
}
