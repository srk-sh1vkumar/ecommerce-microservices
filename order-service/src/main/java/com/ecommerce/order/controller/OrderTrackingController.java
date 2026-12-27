package com.ecommerce.order.controller;

import com.ecommerce.common.security.AccessRules;
import com.ecommerce.order.security.OrderAccess;
import org.springframework.security.access.prepost.PreAuthorize;
import com.ecommerce.order.dto.OrderTrackingResponse;
import com.ecommerce.order.dto.StatusUpdateRequest;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.entity.OrderStatusHistory;
import com.ecommerce.order.service.OrderTrackingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.EnumSet;
import java.util.List;

/**
 * REST API for order tracking and status management.
 * Provides endpoints for customers to track orders and for admins to update order status.
 */
@RestController
@RequestMapping("/api/orders")
@Tag(name = "Order Tracking", description = "Order tracking and status management APIs")
public class OrderTrackingController {

    private static final Logger logger = LoggerFactory.getLogger(OrderTrackingController.class);

    @Autowired
    private OrderTrackingService trackingService;

    /**
     * Get order tracking information with complete timeline.
     *
     * @param orderId Order ID
     * @return Order tracking response with timeline
     */
    @GetMapping("/{orderId}/tracking")
    @PreAuthorize(OrderAccess.OWNER_OR_STAFF)
    @Operation(summary = "Get order tracking", description = "Retrieve order tracking information with complete timeline")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved tracking information"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<OrderTrackingResponse> getOrderTracking(
            @Parameter(description = "Order ID", required = true)
            @PathVariable String orderId) {
        logger.info("GET /api/orders/{}/tracking - Fetching tracking info", orderId);

        try {
            OrderTrackingResponse response = trackingService.getOrderTracking(orderId);
            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException e) {
            logger.error("Order not found: {}", orderId, e);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Get order status timeline (history of status changes).
     *
     * @param orderId Order ID
     * @return List of status history entries
     */
    @GetMapping("/{orderId}/timeline")
    @PreAuthorize(OrderAccess.OWNER_OR_STAFF)
    @Operation(summary = "Get order timeline", description = "Retrieve complete history of order status changes")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved timeline"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<List<OrderStatusHistory>> getOrderTimeline(
            @Parameter(description = "Order ID", required = true)
            @PathVariable String orderId) {
        logger.info("GET /api/orders/{}/timeline - Fetching timeline", orderId);

        try {
            List<OrderStatusHistory> timeline = trackingService.getOrderTimeline(orderId);
            return ResponseEntity.ok(timeline);
        } catch (IllegalArgumentException e) {
            logger.error("Order not found: {}", orderId, e);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Update order status.
     *
     * @param orderId Order ID
     * @param request Status update request
     * @return Updated order
     */
    @PutMapping("/{orderId}/status")
    @PreAuthorize(AccessRules.STAFF)
    @Operation(summary = "Update order status", description = "Update order status with validation")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully updated order status"),
            @ApiResponse(responseCode = "400", description = "Invalid status transition"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<?> updateOrderStatus(
            @Parameter(description = "Order ID", required = true)
            @PathVariable String orderId,
            @RequestBody StatusUpdateRequest request) {
        logger.info("PUT /api/orders/{}/status - Updating to status: {}", orderId, request.getNewStatus());

        try {
            Order order = trackingService.updateOrderStatus(orderId, request);
            return ResponseEntity.ok(order);
        } catch (IllegalArgumentException e) {
            logger.error("Order not found: {}", orderId, e);
            return ResponseEntity.notFound().build();
        } catch (IllegalStateException e) {
            logger.error("Invalid status transition: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Get available status transitions for an order.
     *
     * @param orderId Order ID
     * @return Set of valid next statuses
     */
    @GetMapping("/{orderId}/available-transitions")
    @PreAuthorize(OrderAccess.OWNER_OR_STAFF)
    @Operation(summary = "Get available transitions", description = "Get all possible next statuses for an order")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved available transitions"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<EnumSet<OrderStatus>> getAvailableTransitions(
            @Parameter(description = "Order ID", required = true)
            @PathVariable String orderId) {
        logger.info("GET /api/orders/{}/available-transitions - Fetching valid transitions", orderId);

        try {
            EnumSet<OrderStatus> transitions = trackingService.getAvailableTransitions(orderId);
            return ResponseEntity.ok(transitions);
        } catch (IllegalArgumentException e) {
            logger.error("Order not found: {}", orderId, e);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Confirm order (PENDING -> CONFIRMED).
     *
     * @param orderId Order ID
     * @return Updated order
     */
    @PostMapping("/{orderId}/confirm")
    @PreAuthorize(AccessRules.STAFF)
    @Operation(summary = "Confirm order", description = "Mark order as confirmed (payment successful)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully confirmed order"),
            @ApiResponse(responseCode = "400", description = "Invalid status transition"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<?> confirmOrder(
            @Parameter(description = "Order ID", required = true)
            @PathVariable String orderId) {
        logger.info("POST /api/orders/{}/confirm - Confirming order", orderId);

        try {
            Order order = trackingService.confirmOrder(orderId);
            return ResponseEntity.ok(order);
        } catch (IllegalArgumentException e) {
            logger.error("Order not found: {}", orderId, e);
            return ResponseEntity.notFound().build();
        } catch (IllegalStateException e) {
            logger.error("Invalid status transition: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Ship order (CONFIRMED -> SHIPPED).
     *
     * @param orderId Order ID
     * @param trackingNumber Carrier tracking number
     * @param carrier Shipping carrier
     * @return Updated order
     */
    @PostMapping("/{orderId}/ship")
    @PreAuthorize(AccessRules.STAFF)
    @Operation(summary = "Ship order", description = "Mark order as shipped with tracking information")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully shipped order"),
            @ApiResponse(responseCode = "400", description = "Invalid status transition"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<?> shipOrder(
            @Parameter(description = "Order ID", required = true)
            @PathVariable String orderId,
            @Parameter(description = "Carrier tracking number", required = true)
            @RequestParam String trackingNumber,
            @Parameter(description = "Shipping carrier (e.g., FEDEX_GROUND, UPS_2DAY)", required = true)
            @RequestParam String carrier) {
        logger.info("POST /api/orders/{}/ship - Shipping order with tracking: {}", orderId, trackingNumber);

        try {
            Order order = trackingService.shipOrder(orderId, trackingNumber, carrier);
            return ResponseEntity.ok(order);
        } catch (IllegalArgumentException e) {
            logger.error("Order not found: {}", orderId, e);
            return ResponseEntity.notFound().build();
        } catch (IllegalStateException e) {
            logger.error("Invalid status transition: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Mark order as delivered (SHIPPED -> DELIVERED).
     *
     * @param orderId Order ID
     * @return Updated order
     */
    @PostMapping("/{orderId}/deliver")
    @PreAuthorize(AccessRules.STAFF)
    @Operation(summary = "Mark order as delivered", description = "Mark order as successfully delivered")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully marked as delivered"),
            @ApiResponse(responseCode = "400", description = "Invalid status transition"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<?> deliverOrder(
            @Parameter(description = "Order ID", required = true)
            @PathVariable String orderId) {
        logger.info("POST /api/orders/{}/deliver - Marking order as delivered", orderId);

        try {
            Order order = trackingService.deliverOrder(orderId);
            return ResponseEntity.ok(order);
        } catch (IllegalArgumentException e) {
            logger.error("Order not found: {}", orderId, e);
            return ResponseEntity.notFound().build();
        } catch (IllegalStateException e) {
            logger.error("Invalid status transition: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Cancel order.
     *
     * @param orderId Order ID
     * @param reason Cancellation reason
     * @return Updated order
     */
    @PostMapping("/{orderId}/cancel")
    @PreAuthorize(OrderAccess.OWNER_OR_STAFF)
    @Operation(summary = "Cancel order", description = "Cancel an order with reason")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully cancelled order"),
            @ApiResponse(responseCode = "400", description = "Invalid status transition"),
            @ApiResponse(responseCode = "404", description = "Order not found")
    })
    public ResponseEntity<?> cancelOrder(
            @Parameter(description = "Order ID", required = true)
            @PathVariable String orderId,
            @Parameter(description = "Cancellation reason", required = false)
            @RequestParam(required = false, defaultValue = "Customer requested cancellation") String reason) {
        logger.info("POST /api/orders/{}/cancel - Cancelling order: {}", orderId, reason);

        try {
            Order order = trackingService.cancelOrder(orderId, reason);
            return ResponseEntity.ok(order);
        } catch (IllegalArgumentException e) {
            logger.error("Order not found: {}", orderId, e);
            return ResponseEntity.notFound().build();
        } catch (IllegalStateException e) {
            logger.error("Invalid status transition: {}", e.getMessage(), e);
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
