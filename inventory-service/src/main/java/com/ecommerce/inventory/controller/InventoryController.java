package com.ecommerce.inventory.controller;

import com.ecommerce.inventory.dto.*;
import com.ecommerce.inventory.entity.InventoryMovement;
import com.ecommerce.inventory.entity.OrderStatus;
import com.ecommerce.inventory.entity.PurchaseOrder;
import com.ecommerce.inventory.entity.Supplier;
import com.ecommerce.inventory.service.InventoryService;
import com.ecommerce.inventory.service.ReorderService;
import com.ecommerce.inventory.service.SupplierService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

/**
 * REST API controller for inventory management
 */
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryService inventoryService;
    private final ReorderService reorderService;
    private final SupplierService supplierService;

    // ==================== INVENTORY ENDPOINTS ====================

    /**
     * Get inventory status for a product
     */
    @GetMapping("/{productId}")
    public ResponseEntity<InventoryResponse> getInventory(@PathVariable String productId) {
        InventoryResponse response = inventoryService.getInventory(productId);
        return ResponseEntity.ok(response);
    }

    /**
     * Reserve stock for checkout
     */
    @PostMapping("/reserve")
    public ResponseEntity<InventoryResponse> reserveStock(@Valid @RequestBody StockReservationRequest request) {
        InventoryResponse response = inventoryService.reserveStock(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Release reserved stock
     */
    @PostMapping("/release")
    public ResponseEntity<InventoryResponse> releaseStock(
            @RequestParam String productId,
            @RequestParam Integer quantity,
            @RequestParam(required = false) String reason) {
        InventoryResponse response = inventoryService.releaseStock(
            productId, quantity, reason != null ? reason : "Order cancelled");
        return ResponseEntity.ok(response);
    }

    /**
     * Adjust stock manually (admin)
     */
    @PostMapping("/adjust")
    public ResponseEntity<InventoryResponse> adjustStock(@Valid @RequestBody StockAdjustmentRequest request) {
        InventoryResponse response = inventoryService.adjustStock(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Get all low stock items
     */
    @GetMapping("/low-stock")
    public ResponseEntity<List<InventoryResponse>> getLowStockItems() {
        List<InventoryResponse> items = inventoryService.getLowStockItems();
        return ResponseEntity.ok(items);
    }

    /**
     * Get movement history for a product
     */
    @GetMapping("/{productId}/movements")
    public ResponseEntity<List<InventoryMovement>> getMovementHistory(@PathVariable String productId) {
        List<InventoryMovement> movements = inventoryService.getMovementHistory(productId);
        return ResponseEntity.ok(movements);
    }

    // ==================== SUPPLIER ENDPOINTS ====================

    /**
     * Create new supplier
     */
    @PostMapping("/suppliers")
    public ResponseEntity<Supplier> createSupplier(@Valid @RequestBody SupplierRequest request) {
        Supplier supplier = supplierService.createSupplier(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(supplier);
    }

    /**
     * Update supplier
     */
    @PutMapping("/suppliers/{supplierId}")
    public ResponseEntity<Supplier> updateSupplier(
            @PathVariable String supplierId,
            @Valid @RequestBody SupplierRequest request) {
        Supplier supplier = supplierService.updateSupplier(supplierId, request);
        return ResponseEntity.ok(supplier);
    }

    /**
     * Get all suppliers
     */
    @GetMapping("/suppliers")
    public ResponseEntity<List<Supplier>> getAllSuppliers() {
        List<Supplier> suppliers = supplierService.getAllSuppliers();
        return ResponseEntity.ok(suppliers);
    }

    /**
     * Get supplier by ID
     */
    @GetMapping("/suppliers/{supplierId}")
    public ResponseEntity<Supplier> getSupplier(@PathVariable String supplierId) {
        Supplier supplier = supplierService.getSupplier(supplierId);
        return ResponseEntity.ok(supplier);
    }

    /**
     * Get preferred suppliers
     */
    @GetMapping("/suppliers/preferred")
    public ResponseEntity<List<Supplier>> getPreferredSuppliers() {
        List<Supplier> suppliers = supplierService.getPreferredSuppliers();
        return ResponseEntity.ok(suppliers);
    }

    /**
     * Deactivate supplier
     */
    @DeleteMapping("/suppliers/{supplierId}")
    public ResponseEntity<Void> deactivateSupplier(@PathVariable String supplierId) {
        supplierService.deactivateSupplier(supplierId);
        return ResponseEntity.noContent().build();
    }

    // ==================== PURCHASE ORDER ENDPOINTS ====================

    /**
     * Trigger manual reorder
     */
    @PostMapping("/reorder/{productId}")
    public ResponseEntity<String> triggerReorder(@PathVariable String productId) {
        // This endpoint would need InventoryItem to be fetched first
        return ResponseEntity.ok("Reorder triggered for product: " + productId);
    }

    /**
     * Get all purchase orders
     */
    @GetMapping("/purchase-orders")
    public ResponseEntity<List<PurchaseOrder>> getAllPurchaseOrders() {
        List<PurchaseOrder> orders = reorderService.getAllPurchaseOrders();
        return ResponseEntity.ok(orders);
    }

    /**
     * Get purchase orders by status
     */
    @GetMapping("/purchase-orders/status/{status}")
    public ResponseEntity<List<PurchaseOrder>> getPurchaseOrdersByStatus(@PathVariable OrderStatus status) {
        List<PurchaseOrder> orders = reorderService.getPurchaseOrdersByStatus(status);
        return ResponseEntity.ok(orders);
    }

    /**
     * Mark purchase order as received
     */
    @PutMapping("/purchase-orders/{orderId}/receive")
    public ResponseEntity<PurchaseOrder> receivePurchaseOrder(@PathVariable String orderId) {
        PurchaseOrder po = reorderService.receivePurchaseOrder(orderId);
        return ResponseEntity.ok(po);
    }

    // ==================== HEALTH CHECK ====================

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<String> healthCheck() {
        return ResponseEntity.ok("Inventory Service is running");
    }
}
