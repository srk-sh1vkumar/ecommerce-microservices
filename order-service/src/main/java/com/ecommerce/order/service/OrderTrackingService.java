package com.ecommerce.order.service;

import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.entity.OrderStatusHistory;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.repository.OrderStatusHistoryRepository;
import com.ecommerce.order.dto.OrderTrackingResponse;
import com.ecommerce.order.dto.StatusUpdateRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Service for managing order tracking and status transitions.
 * Implements state machine logic for order status changes.
 */
@Service
public class OrderTrackingService {

    private static final Logger logger = LoggerFactory.getLogger(OrderTrackingService.class);

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderStatusHistoryRepository statusHistoryRepository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    // State machine: Valid state transitions
    private static final Map<OrderStatus, EnumSet<OrderStatus>> VALID_TRANSITIONS = new EnumMap<>(OrderStatus.class);

    static {
        // Define valid state transitions
        VALID_TRANSITIONS.put(OrderStatus.PENDING, EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED));
        VALID_TRANSITIONS.put(OrderStatus.CONFIRMED, EnumSet.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED));
        VALID_TRANSITIONS.put(OrderStatus.SHIPPED, EnumSet.of(OrderStatus.DELIVERED, OrderStatus.CANCELLED));
        VALID_TRANSITIONS.put(OrderStatus.DELIVERED, EnumSet.noneOf(OrderStatus.class)); // Terminal state
        VALID_TRANSITIONS.put(OrderStatus.CANCELLED, EnumSet.noneOf(OrderStatus.class)); // Terminal state
    }

    /**
     * Update order status with validation and event publishing.
     *
     * @param orderId Order ID
     * @param request Status update request
     * @return Updated order
     */
    @Transactional
    public Order updateOrderStatus(String orderId, StatusUpdateRequest request) {
        logger.info("Updating order status: orderId={}, newStatus={}", orderId, request.getNewStatus());

        // Fetch order
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        OrderStatus currentStatus = order.getStatus();
        OrderStatus newStatus = request.getNewStatus();

        // Validate transition
        if (!isValidTransition(currentStatus, newStatus)) {
            throw new IllegalStateException(
                    String.format("Invalid status transition from %s to %s", currentStatus, newStatus)
            );
        }

        // Update order status
        order.setStatus(newStatus);
        orderRepository.save(order);

        // Record status history
        OrderStatusHistory history = new OrderStatusHistory(orderId, newStatus, currentStatus, request.getNotes());
        history.setTrackingNumber(request.getTrackingNumber());
        history.setCarrier(request.getCarrier());
        history.setLocation(request.getLocation());
        history.setUpdatedBy(request.getUpdatedBy() != null ? request.getUpdatedBy() : "SYSTEM");

        // Calculate estimated delivery date for SHIPPED status
        if (newStatus == OrderStatus.SHIPPED) {
            history.setEstimatedDeliveryDate(calculateEstimatedDelivery(request.getCarrier()));
        }

        statusHistoryRepository.save(history);

        // Publish status change event for notifications
        publishStatusChangeEvent(order, currentStatus, newStatus, history);

        logger.info("Order status updated successfully: orderId={}, status={}", orderId, newStatus);
        return order;
    }

    /**
     * Check if a status transition is valid.
     *
     * @param from Current status
     * @param to Target status
     * @return true if transition is allowed
     */
    public boolean isValidTransition(OrderStatus from, OrderStatus to) {
        if (from == to) {
            return false; // No self-transition
        }

        EnumSet<OrderStatus> allowedTransitions = VALID_TRANSITIONS.get(from);
        return allowedTransitions != null && allowedTransitions.contains(to);
    }

    /**
     * Get order tracking information with timeline.
     *
     * @param orderId Order ID
     * @return Tracking response with timeline
     */
    public OrderTrackingResponse getOrderTracking(String orderId) {
        logger.info("Fetching order tracking: orderId={}", orderId);

        // Fetch order
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        // Fetch status history
        List<OrderStatusHistory> timeline = statusHistoryRepository.findByOrderIdOrderByTimestampAsc(orderId);

        // Get latest history entry for tracking details
        OrderStatusHistory latestHistory = timeline.isEmpty() ? null : timeline.get(timeline.size() - 1);

        // Build response
        OrderTrackingResponse response = new OrderTrackingResponse();
        response.setOrderId(orderId);
        response.setCurrentStatus(order.getStatus());
        response.setOrderDate(order.getOrderDate());
        response.setTimeline(timeline);

        if (latestHistory != null) {
            response.setTrackingNumber(latestHistory.getTrackingNumber());
            response.setCarrier(latestHistory.getCarrier());
            response.setEstimatedDeliveryDate(latestHistory.getEstimatedDeliveryDate());
            response.setLastLocation(latestHistory.getLocation());
        }

        return response;
    }

    /**
     * Get order timeline (history of status changes).
     *
     * @param orderId Order ID
     * @return List of status history entries
     */
    public List<OrderStatusHistory> getOrderTimeline(String orderId) {
        return statusHistoryRepository.findByOrderIdOrderByTimestampAsc(orderId);
    }

    /**
     * Confirm order (PENDING -> CONFIRMED).
     *
     * @param orderId Order ID
     * @return Updated order
     */
    public Order confirmOrder(String orderId) {
        StatusUpdateRequest request = new StatusUpdateRequest();
        request.setNewStatus(OrderStatus.CONFIRMED);
        request.setNotes("Order confirmed - payment successful");
        return updateOrderStatus(orderId, request);
    }

    /**
     * Ship order (CONFIRMED -> SHIPPED).
     *
     * @param orderId Order ID
     * @param trackingNumber Carrier tracking number
     * @param carrier Shipping carrier
     * @return Updated order
     */
    public Order shipOrder(String orderId, String trackingNumber, String carrier) {
        StatusUpdateRequest request = new StatusUpdateRequest();
        request.setNewStatus(OrderStatus.SHIPPED);
        request.setTrackingNumber(trackingNumber);
        request.setCarrier(carrier);
        request.setNotes("Order shipped");
        return updateOrderStatus(orderId, request);
    }

    /**
     * Mark order as delivered (SHIPPED -> DELIVERED).
     *
     * @param orderId Order ID
     * @return Updated order
     */
    public Order deliverOrder(String orderId) {
        StatusUpdateRequest request = new StatusUpdateRequest();
        request.setNewStatus(OrderStatus.DELIVERED);
        request.setNotes("Order delivered successfully");
        return updateOrderStatus(orderId, request);
    }

    /**
     * Cancel order.
     *
     * @param orderId Order ID
     * @param reason Cancellation reason
     * @return Updated order
     */
    public Order cancelOrder(String orderId, String reason) {
        StatusUpdateRequest request = new StatusUpdateRequest();
        request.setNewStatus(OrderStatus.CANCELLED);
        request.setNotes("Order cancelled: " + reason);
        return updateOrderStatus(orderId, request);
    }

    /**
     * Calculate estimated delivery date based on carrier.
     *
     * @param carrier Shipping carrier
     * @return Estimated delivery date
     */
    private LocalDateTime calculateEstimatedDelivery(String carrier) {
        // Default delivery times (in days) by carrier
        int deliveryDays = switch (carrier != null ? carrier.toUpperCase() : "") {
            case "FEDEX_EXPRESS", "UPS_NEXT_DAY" -> 1;
            case "FEDEX_2DAY", "UPS_2DAY" -> 2;
            case "FEDEX_GROUND", "UPS_GROUND" -> 5;
            case "USPS_PRIORITY" -> 3;
            case "USPS_FIRST_CLASS" -> 4;
            default -> 7; // Standard shipping
        };

        return LocalDateTime.now().plusDays(deliveryDays);
    }

    /**
     * Publish status change event for notifications.
     *
     * @param order Updated order
     * @param oldStatus Previous status
     * @param newStatus New status
     * @param history Status history entry
     */
    private void publishStatusChangeEvent(Order order, OrderStatus oldStatus,
                                           OrderStatus newStatus, OrderStatusHistory history) {
        // Create and publish event (will be handled by notification listeners)
        OrderStatusChangedEvent event = new OrderStatusChangedEvent(
                order.getId(),
                order.getUserEmail(),
                oldStatus,
                newStatus,
                history.getTrackingNumber(),
                history.getCarrier(),
                history.getEstimatedDeliveryDate()
        );

        eventPublisher.publishEvent(event);
        logger.info("Published status change event: orderId={}, status={}", order.getId(), newStatus);
    }

    /**
     * Get all possible next statuses for an order.
     *
     * @param orderId Order ID
     * @return Set of valid next statuses
     */
    public EnumSet<OrderStatus> getAvailableTransitions(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found: " + orderId));

        OrderStatus currentStatus = order.getStatus();
        EnumSet<OrderStatus> transitions = VALID_TRANSITIONS.get(currentStatus);
        return transitions != null ? EnumSet.copyOf(transitions) : EnumSet.noneOf(OrderStatus.class);
    }

    /**
     * Event class for order status changes.
     */
    public static class OrderStatusChangedEvent {
        private final String orderId;
        private final String userEmail;
        private final OrderStatus oldStatus;
        private final OrderStatus newStatus;
        private final String trackingNumber;
        private final String carrier;
        private final LocalDateTime estimatedDeliveryDate;

        public OrderStatusChangedEvent(String orderId, String userEmail, OrderStatus oldStatus,
                                       OrderStatus newStatus, String trackingNumber, String carrier,
                                       LocalDateTime estimatedDeliveryDate) {
            this.orderId = orderId;
            this.userEmail = userEmail;
            this.oldStatus = oldStatus;
            this.newStatus = newStatus;
            this.trackingNumber = trackingNumber;
            this.carrier = carrier;
            this.estimatedDeliveryDate = estimatedDeliveryDate;
        }

        public String getOrderId() { return orderId; }
        public String getUserEmail() { return userEmail; }
        public OrderStatus getOldStatus() { return oldStatus; }
        public OrderStatus getNewStatus() { return newStatus; }
        public String getTrackingNumber() { return trackingNumber; }
        public String getCarrier() { return carrier; }
        public LocalDateTime getEstimatedDeliveryDate() { return estimatedDeliveryDate; }
    }
}
