package com.ecommerce.inventory.service;

import com.ecommerce.inventory.entity.InventoryItem;
import com.ecommerce.inventory.repository.InventoryItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Scheduled service for monitoring stock levels and triggering alerts/reorders
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StockMonitoringService {

    private final InventoryItemRepository inventoryRepository;
    private final ReorderService reorderService;

    /**
     * Check stock levels every 2 hours and trigger reorders if needed
     */
    @Scheduled(cron = "0 0 */2 * * *") // Every 2 hours
    public void monitorStockLevels() {
        log.info("Running scheduled stock monitoring check");

        List<InventoryItem> allItems = inventoryRepository.findAll();
        int lowStockCount = 0;
        int criticalStockCount = 0;
        int reordersTriggered = 0;

        for (InventoryItem item : allItems) {
            int available = item.getQuantity() - item.getReservedQuantity();

            // Check if reorder is needed
            if (available <= item.getReorderPoint()) {
                log.warn("Product {} below reorder point. Available: {}, Reorder Point: {}",
                         item.getProductId(), available, item.getReorderPoint());

                // Trigger automatic reorder
                try {
                    reorderService.triggerAutomaticReorder(item);
                    reordersTriggered++;
                } catch (Exception e) {
                    log.error("Failed to trigger reorder for product {}: {}",
                             item.getProductId(), e.getMessage());
                }
            }

            // Track stock status
            if (available <= 0) {
                criticalStockCount++;
                log.error("CRITICAL: Product {} is OUT OF STOCK", item.getProductId());
            } else if (available <= item.getMinimumStock() * 0.2) {
                criticalStockCount++;
                log.error("CRITICAL: Product {} below 20% minimum stock", item.getProductId());
            } else if (available <= item.getMinimumStock()) {
                lowStockCount++;
                log.warn("LOW STOCK: Product {} below minimum stock", item.getProductId());
            }
        }

        log.info("Stock monitoring complete. Low: {}, Critical: {}, Reorders triggered: {}",
                 lowStockCount, criticalStockCount, reordersTriggered);
    }

    /**
     * Send alerts for low stock items
     */
    private void sendLowStockAlert(InventoryItem item, String severity) {
        // TODO: Integrate with notification-service
        log.warn("[{}] Alert for product {}: Available={}, Minimum={}",
                 severity, item.getProductId(),
                 item.getQuantity() - item.getReservedQuantity(),
                 item.getMinimumStock());
    }
}
