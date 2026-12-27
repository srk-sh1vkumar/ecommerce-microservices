package com.ecommerce.product.controller;

import com.ecommerce.product.entity.*;
import com.ecommerce.product.service.InventoryService;
import com.ecommerce.product.repository.VendorRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Inventory Management Controller.
 * Handles stock adjustments, reservations, vendor management, and audit trails.
 */
@RestController
@RequestMapping("/api/inventory")
@Tag(name = "Inventory Management", description = "APIs for managing stock, reservations, vendors, and reordering")
public class InventoryController {

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private VendorRepository vendorRepository;

    // ========== Stock Adjustment Endpoints ==========

    @Operation(
            summary = "Adjust Stock",
            description = "Manually adjust product stock levels. Records adjustment in audit trail. Requires ADMIN or MANAGER role.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Stock adjusted successfully",
                    content = @Content(schema = @Schema(implementation = Product.class))),
            @ApiResponse(responseCode = "400", description = "Invalid adjustment request"),
            @ApiResponse(responseCode = "404", description = "Product not found"),
            @ApiResponse(responseCode = "403", description = "Insufficient permissions")
    })
    @PostMapping("/{productId}/adjust")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<?> adjustStock(
            @Parameter(description = "Product ID", required = true)
            @PathVariable String productId,
            @Parameter(description = "Stock adjustment request", required = true)
            @Valid @RequestBody StockAdjustmentRequest request) {
        try {
            Product updatedProduct = inventoryService.adjustStock(
                    productId,
                    request.getQuantity(),
                    request.getType(),
                    request.getReason(),
                    request.getReferenceId(),
                    request.getPerformedBy()
            );
            return ResponseEntity.ok(updatedProduct);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("error", "Product not found", "message", e.getMessage())
            );
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    Map.of("error", "Invalid adjustment", "message", e.getMessage())
            );
        }
    }

    // ========== Reservation Endpoints ==========

    @Operation(
            summary = "Reserve Stock",
            description = "Reserve stock for a pending order. Stock is unavailable until released or fulfilled.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Stock reserved successfully"),
            @ApiResponse(responseCode = "400", description = "Insufficient available stock"),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    @PostMapping("/{productId}/reserve")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'MANAGER')")
    public ResponseEntity<?> reserveStock(
            @Parameter(description = "Product ID", required = true)
            @PathVariable String productId,
            @Parameter(description = "Reservation request", required = true)
            @Valid @RequestBody ReservationRequest request) {
        try {
            Product updatedProduct = inventoryService.reserveStock(
                    productId,
                    request.getQuantity(),
                    request.getOrderId()
            );
            return ResponseEntity.ok(Map.of(
                    "productId", updatedProduct.getId(),
                    "reserved", request.getQuantity(),
                    "totalReserved", updatedProduct.getReservedQuantity(),
                    "availableStock", updatedProduct.getAvailableQuantity()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("error", "Product not found", "message", e.getMessage())
            );
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    Map.of("error", "Insufficient stock", "message", e.getMessage())
            );
        }
    }

    @Operation(
            summary = "Release Reserved Stock",
            description = "Release previously reserved stock (e.g., when order is cancelled).",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Stock released successfully"),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    @PostMapping("/{productId}/release")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'MANAGER')")
    public ResponseEntity<?> releaseStock(
            @Parameter(description = "Product ID", required = true)
            @PathVariable String productId,
            @Parameter(description = "Release request", required = true)
            @Valid @RequestBody ReservationRequest request) {
        try {
            Product updatedProduct = inventoryService.releaseStock(
                    productId,
                    request.getQuantity(),
                    request.getOrderId()
            );
            return ResponseEntity.ok(Map.of(
                    "productId", updatedProduct.getId(),
                    "released", request.getQuantity(),
                    "totalReserved", updatedProduct.getReservedQuantity(),
                    "availableStock", updatedProduct.getAvailableQuantity()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("error", "Product not found", "message", e.getMessage())
            );
        }
    }

    @Operation(
            summary = "Fulfill Order",
            description = "Reduce stock and reserved quantity when order is shipped/completed.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Order fulfilled, stock reduced"),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    @PostMapping("/{productId}/fulfill")
    @PreAuthorize("hasAnyRole('SERVICE', 'ADMIN', 'MANAGER')")
    public ResponseEntity<?> fulfillOrder(
            @Parameter(description = "Product ID", required = true)
            @PathVariable String productId,
            @Parameter(description = "Fulfillment request", required = true)
            @Valid @RequestBody ReservationRequest request) {
        try {
            Product updatedProduct = inventoryService.fulfillOrder(
                    productId,
                    request.getQuantity(),
                    request.getOrderId()
            );
            return ResponseEntity.ok(Map.of(
                    "productId", updatedProduct.getId(),
                    "fulfilled", request.getQuantity(),
                    "stockQuantity", updatedProduct.getStockQuantity(),
                    "reservedQuantity", updatedProduct.getReservedQuantity(),
                    "availableStock", updatedProduct.getAvailableQuantity(),
                    "isLowStock", updatedProduct.isLowStock()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("error", "Product not found", "message", e.getMessage())
            );
        }
    }

    // ========== Low Stock Monitoring Endpoints ==========

    @Operation(
            summary = "Get Low Stock Products",
            description = "Retrieve all products at or below their reorder point. Useful for procurement dashboards."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Low stock products retrieved successfully")
    })
    @GetMapping("/low-stock")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<Map<String, Object>> getLowStockProducts() {
        List<Product> lowStockProducts = inventoryService.getLowStockProducts();

        Map<String, Object> response = new HashMap<>();
        response.put("count", lowStockProducts.size());
        response.put("products", lowStockProducts);
        response.put("message", String.format("Found %d products requiring reorder", lowStockProducts.size()));

        return ResponseEntity.ok(response);
    }

    @Operation(
            summary = "Manually Trigger Vendor Notification",
            description = "Send low stock notification email to vendor for a specific product. Requires ADMIN or MANAGER role.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Vendor notification sent"),
            @ApiResponse(responseCode = "404", description = "Product not found"),
            @ApiResponse(responseCode = "400", description = "No vendor assigned or email disabled")
    })
    @PostMapping("/{productId}/notify-vendor")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<?> notifyVendor(
            @Parameter(description = "Product ID", required = true)
            @PathVariable String productId) {
        try {
            Product product = inventoryService.getLowStockProducts().stream()
                    .filter(p -> p.getId().equals(productId))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Product not found or not low stock"));

            inventoryService.notifyVendorLowStock(product);

            return ResponseEntity.ok(Map.of(
                    "message", "Vendor notification sent successfully",
                    "productId", productId,
                    "productName", product.getName(),
                    "vendorId", product.getVendorId()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("error", "Product not found", "message", e.getMessage())
            );
        }
    }

    // ========== Audit Trail Endpoints ==========

    @Operation(
            summary = "Get Inventory Adjustments",
            description = "Retrieve audit trail of all stock adjustments for a product."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Adjustments retrieved successfully")
    })
    @GetMapping("/{productId}/adjustments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<Page<InventoryAdjustment>> getProductAdjustments(
            @Parameter(description = "Product ID", required = true)
            @PathVariable String productId,
            @Parameter(description = "Page number (0-indexed)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size", example = "20")
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<InventoryAdjustment> adjustments =
                inventoryService.getProductAdjustments(productId, pageable);
        return ResponseEntity.ok(adjustments);
    }

    @Operation(
            summary = "Get Adjustments by Type",
            description = "Filter inventory adjustments by adjustment type (RESTOCK, SALE, RESERVE, etc.)."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Adjustments retrieved successfully")
    })
    @GetMapping("/adjustments/by-type")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<Page<InventoryAdjustment>> getAdjustmentsByType(
            @Parameter(description = "Adjustment type", required = true)
            @RequestParam AdjustmentType type,
            @Parameter(description = "Page number (0-indexed)", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size", example = "20")
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<InventoryAdjustment> adjustments =
                inventoryService.getAdjustmentsByType(type, pageable);
        return ResponseEntity.ok(adjustments);
    }

    // ========== Vendor Management Endpoints ==========

    @Operation(
            summary = "Get All Vendors",
            description = "Retrieve list of all registered vendors."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Vendors retrieved successfully")
    })
    @GetMapping("/vendors")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<List<Vendor>> getAllVendors() {
        List<Vendor> vendors = vendorRepository.findAll();
        return ResponseEntity.ok(vendors);
    }

    @Operation(
            summary = "Get Active Vendors",
            description = "Retrieve only vendors with ACTIVE status."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Active vendors retrieved")
    })
    @GetMapping("/vendors/active")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<List<Vendor>> getActiveVendors() {
        List<Vendor> vendors = vendorRepository.findByStatus(VendorStatus.ACTIVE);
        return ResponseEntity.ok(vendors);
    }

    @Operation(
            summary = "Create Vendor",
            description = "Register a new vendor. Requires ADMIN role.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Vendor created successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid vendor data")
    })
    @PostMapping("/vendors")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Vendor> createVendor(
            @Parameter(description = "Vendor data", required = true)
            @Valid @RequestBody Vendor vendor) {
        Vendor savedVendor = vendorRepository.save(vendor);
        return ResponseEntity.status(HttpStatus.CREATED).body(savedVendor);
    }

    @Operation(
            summary = "Update Vendor",
            description = "Update existing vendor information. Requires ADMIN role.",
            security = @SecurityRequirement(name = "bearer-jwt")
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Vendor updated successfully"),
            @ApiResponse(responseCode = "404", description = "Vendor not found")
    })
    @PutMapping("/vendors/{vendorId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateVendor(
            @Parameter(description = "Vendor ID", required = true)
            @PathVariable String vendorId,
            @Parameter(description = "Updated vendor data", required = true)
            @Valid @RequestBody Vendor vendor) {
        Vendor existingVendor = vendorRepository.findById(vendorId).orElse(null);
        if (existingVendor == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of("error", "Vendor not found", "vendorId", vendorId)
            );
        }

        vendor.setId(vendorId);
        Vendor updatedVendor = vendorRepository.save(vendor);
        return ResponseEntity.ok(updatedVendor);
    }

    // ========== Request DTOs ==========

    /**
     * Request DTO for stock adjustments.
     */
    public static class StockAdjustmentRequest {
        private Integer quantity;
        private AdjustmentType type;
        private String reason;
        private String referenceId;
        private String performedBy;

        public Integer getQuantity() {
            return quantity;
        }

        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }

        public AdjustmentType getType() {
            return type;
        }

        public void setType(AdjustmentType type) {
            this.type = type;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }

        public String getReferenceId() {
            return referenceId;
        }

        public void setReferenceId(String referenceId) {
            this.referenceId = referenceId;
        }

        public String getPerformedBy() {
            return performedBy;
        }

        public void setPerformedBy(String performedBy) {
            this.performedBy = performedBy;
        }
    }

    /**
     * Request DTO for stock reservations and releases.
     */
    public static class ReservationRequest {
        private Integer quantity;
        private String orderId;

        public Integer getQuantity() {
            return quantity;
        }

        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }

        public String getOrderId() {
            return orderId;
        }

        public void setOrderId(String orderId) {
            this.orderId = orderId;
        }
    }
}
