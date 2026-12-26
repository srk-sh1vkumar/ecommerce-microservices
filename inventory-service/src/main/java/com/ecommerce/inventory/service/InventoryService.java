package com.ecommerce.inventory.service;

import com.ecommerce.inventory.dto.InventoryResponse;
import com.ecommerce.inventory.dto.StockAdjustmentRequest;
import com.ecommerce.inventory.dto.StockReservationRequest;
import com.ecommerce.inventory.entity.InventoryItem;
import com.ecommerce.inventory.entity.InventoryMovement;
import com.ecommerce.inventory.entity.MovementType;
import com.ecommerce.inventory.repository.InventoryItemRepository;
import com.ecommerce.inventory.repository.InventoryMovementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Core inventory management service
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class InventoryService {

    private final InventoryItemRepository inventoryRepository;
    private final InventoryMovementRepository movementRepository;

    /**
     * Get inventory status for a product
     */
    @Cacheable(value = "inventory", key = "#productId")
    public InventoryResponse getInventory(String productId) {
        InventoryItem item = inventoryRepository.findByProductId(productId)
            .orElseThrow(() -> new RuntimeException("Inventory not found for product: " + productId));
        return InventoryResponse.fromEntity(item);
    }

    /**
     * Reserve stock during checkout
     */
    @Transactional
    @CacheEvict(value = "inventory", key = "#request.productId")
    public InventoryResponse reserveStock(StockReservationRequest request) {
        InventoryItem item = inventoryRepository.findByProductId(request.getProductId())
            .orElseThrow(() -> new RuntimeException("Product not found: " + request.getProductId()));

        int available = item.getQuantity() - item.getReservedQuantity();
        if (available < request.getQuantity()) {
            throw new RuntimeException("Insufficient stock. Available: " + available + ", Requested: " + request.getQuantity());
        }

        // Reserve the stock
        item.setReservedQuantity(item.getReservedQuantity() + request.getQuantity());
        item = inventoryRepository.save(item);

        // Log the movement
        logMovement(item, MovementType.RESERVATION, request.getQuantity(), 0,
                    "Reserved for order: " + request.getOrderId(), request.getUserId());

        log.info("Reserved {} units of product {} for order {}",
                 request.getQuantity(), request.getProductId(), request.getOrderId());

        return InventoryResponse.fromEntity(item);
    }

    /**
     * Release reserved stock (e.g., when order is cancelled)
     */
    @Transactional
    @CacheEvict(value = "inventory", key = "#productId")
    public InventoryResponse releaseStock(String productId, Integer quantity, String reason) {
        InventoryItem item = inventoryRepository.findByProductId(productId)
            .orElseThrow(() -> new RuntimeException("Product not found: " + productId));

        if (item.getReservedQuantity() < quantity) {
            throw new RuntimeException("Cannot release more than reserved. Reserved: " + item.getReservedQuantity());
        }

        item.setReservedQuantity(item.getReservedQuantity() - quantity);
        item = inventoryRepository.save(item);

        logMovement(item, MovementType.RELEASE, quantity, 0, reason, "SYSTEM");

        log.info("Released {} units of product {}", quantity, productId);

        return InventoryResponse.fromEntity(item);
    }

    /**
     * Adjust stock manually (admin function)
     */
    @Transactional
    @CacheEvict(value = "inventory", key = "#request.productId")
    public InventoryResponse adjustStock(StockAdjustmentRequest request) {
        InventoryItem item = inventoryRepository.findByProductId(request.getProductId())
            .orElseGet(() -> createNewInventoryItem(request.getProductId()));

        int previousStock = item.getQuantity();
        item.setQuantity(item.getQuantity() + request.getQuantity());

        if (item.getQuantity() < 0) {
            throw new RuntimeException("Stock cannot be negative");
        }

        item = inventoryRepository.save(item);

        MovementType movementType = request.getQuantity() > 0 ? MovementType.RESTOCK : MovementType.ADJUSTMENT;
        logMovement(item, movementType, request.getQuantity(), request.getQuantity(), request.getReason(), request.getUserId());

        log.info("Adjusted stock for product {}: {} -> {} ({})",
                 request.getProductId(), previousStock, item.getQuantity(), request.getReason());

        return InventoryResponse.fromEntity(item);
    }

    /**
     * Add stock delivered by a purchase order
     */
    @Transactional
    @CacheEvict(value = "inventory", key = "#productId")
    public void receiveStock(String productId, int quantity, String purchaseOrderId) {
        InventoryItem item = inventoryRepository.findByProductId(productId)
            .orElseGet(() -> createNewInventoryItem(productId));

        int previousStock = item.getQuantity();
        item.setQuantity(previousStock + quantity);
        item.setLastRestockDate(LocalDateTime.now());
        inventoryRepository.save(item);

        movementRepository.save(InventoryMovement.forRestock(
            productId, quantity, previousStock, purchaseOrderId, "SYSTEM"));

        log.info("Received {} units of product {} from purchase order {}", quantity, productId, purchaseOrderId);
    }

    /**
     * Reduce stock after successful order
     */
    @Transactional
    @CacheEvict(value = "inventory", key = "#productId")
    public void reduceStock(String productId, Integer quantity) {
        InventoryItem item = inventoryRepository.findByProductId(productId)
            .orElseThrow(() -> new RuntimeException("Product not found: " + productId));

        // Reduce both reserved and actual quantity
        item.setReservedQuantity(Math.max(0, item.getReservedQuantity() - quantity));
        item.setQuantity(item.getQuantity() - quantity);

        if (item.getQuantity() < 0) {
            throw new RuntimeException("Insufficient stock");
        }

        inventoryRepository.save(item);
        logMovement(item, MovementType.SALE, -quantity, -quantity, "Sale", "SYSTEM");

        log.info("Reduced stock for product {}: -{} units", productId, quantity);
    }

    /**
     * Get all low stock items
     */
    public List<InventoryResponse> getLowStockItems() {
        List<InventoryItem> items = inventoryRepository.findAll();
        return items.stream()
            .filter(item -> {
                int available = item.getQuantity() - item.getReservedQuantity();
                return available <= item.getReorderPoint();
            })
            .map(InventoryResponse::fromEntity)
            .collect(Collectors.toList());
    }

    /**
     * Get movement history for a product
     */
    public List<InventoryMovement> getMovementHistory(String productId) {
        return movementRepository.findByProductIdOrderByTimestampDesc(productId);
    }

    // Helper methods

    private InventoryItem createNewInventoryItem(String productId) {
        InventoryItem item = new InventoryItem();
        item.setProductId(productId);
        item.setQuantity(0);
        item.setReservedQuantity(0);
        item.setReorderPoint(20);
        item.setReorderQuantity(100);
        item.setMinimumStock(10);
        item.setMaximumStock(500);
        item.setLeadTimeDays(7);
        return item;
    }

    /**
     * @param stockChange change to the stock level; zero when stock is only reserved or released
     */
    private void logMovement(InventoryItem item, MovementType type, Integer quantity,
                            int stockChange, String reason, String userId) {
        InventoryMovement movement = new InventoryMovement();
        movement.setProductId(item.getProductId());
        movement.setMovementType(type);
        movement.setQuantity(quantity);
        movement.setPreviousStock(item.getQuantity() - stockChange);
        movement.setNewStock(item.getQuantity());
        movement.setTimestamp(LocalDateTime.now());
        movement.setReason(reason);
        movement.setUserId(userId);

        movementRepository.save(movement);
    }
}
