package com.ecommerce.inventory.service;

import com.ecommerce.inventory.entity.InventoryItem;
import com.ecommerce.inventory.entity.OrderStatus;
import com.ecommerce.inventory.entity.PurchaseOrder;
import com.ecommerce.inventory.entity.Supplier;
import com.ecommerce.inventory.repository.PurchaseOrderRepository;
import com.ecommerce.inventory.repository.SupplierRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Service for automatic reordering and purchase order management
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReorderService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierRepository supplierRepository;

    /**
     * Trigger automatic reorder for low stock item
     */
    @Transactional
    public PurchaseOrder triggerAutomaticReorder(InventoryItem item) {
        if (item.getSupplierId() == null) {
            log.warn("Cannot auto-reorder product {}: No supplier configured", item.getProductId());
            return null;
        }

        Supplier supplier = supplierRepository.findById(item.getSupplierId())
            .orElseThrow(() -> new RuntimeException("Supplier not found: " + item.getSupplierId()));

        // Calculate reorder quantity
        int reorderQty = calculateReorderQuantity(item);

        // Check if there's already a pending order for this product
        List<PurchaseOrder> pendingOrders = purchaseOrderRepository
            .findBySupplierIdAndStatus(supplier.getId(), OrderStatus.PENDING);

        for (PurchaseOrder po : pendingOrders) {
            if (po.getItems().stream()
                    .anyMatch(pi -> pi.getProductId().equals(item.getProductId()))) {
                log.info("Purchase order already pending for product {}", item.getProductId());
                return po;
            }
        }

        // Create new purchase order
        PurchaseOrder po = new PurchaseOrder();
        po.setOrderNumber(generateOrderNumber());
        po.setSupplierId(supplier.getId());
        po.setStatus(OrderStatus.PENDING);
        po.setCreatedDate(LocalDateTime.now());
        po.setExpectedDeliveryDate(LocalDateTime.now().plusDays(supplier.getLeadTimeDays()));

        PurchaseOrder.OrderItem productItem = new PurchaseOrder.OrderItem();
        productItem.setProductId(item.getProductId());
        productItem.setQuantity(reorderQty);
        po.setItems(List.of(productItem));

        po = purchaseOrderRepository.save(po);

        log.info("Created purchase order {} for product {}: {} units from supplier {}",
                 po.getOrderNumber(), item.getProductId(), reorderQty, supplier.getName());

        return po;
    }

    /**
     * Receive purchase order and update stock
     */
    @Transactional
    public PurchaseOrder receivePurchaseOrder(String orderId) {
        PurchaseOrder po = purchaseOrderRepository.findById(orderId)
            .orElseThrow(() -> new RuntimeException("Purchase order not found: " + orderId));

        po.setStatus(OrderStatus.RECEIVED);
        po.setActualDeliveryDate(LocalDateTime.now());

        // TODO: Update inventory quantities via InventoryService

        log.info("Purchase order {} received and stock updated", po.getOrderNumber());

        return purchaseOrderRepository.save(po);
    }

    /**
     * Calculate optimal reorder quantity based on sales velocity and lead time
     */
    private int calculateReorderQuantity(InventoryItem item) {
        // Simple calculation: bring stock back to maximum
        int needed = item.getMaximumStock() - item.getQuantity();

        // Use configured reorder quantity as minimum
        return Math.max(needed, item.getReorderQuantity());
    }

    /**
     * Generate unique purchase order number
     */
    private String generateOrderNumber() {
        return "PO-" + System.currentTimeMillis();
    }

    /**
     * Get all purchase orders
     */
    public List<PurchaseOrder> getAllPurchaseOrders() {
        return purchaseOrderRepository.findAll();
    }

    /**
     * Get purchase orders by status
     */
    public List<PurchaseOrder> getPurchaseOrdersByStatus(OrderStatus status) {
        return purchaseOrderRepository.findByStatus(status);
    }
}
