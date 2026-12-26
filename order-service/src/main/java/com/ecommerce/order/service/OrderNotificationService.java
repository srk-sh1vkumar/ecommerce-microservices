package com.ecommerce.order.service;

import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.service.OrderTrackingService.OrderStatusChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * Service for sending real-time order tracking notifications via WebSocket.
 * Listens to OrderStatusChangedEvent and broadcasts updates to subscribed clients.
 */
@Service
public class OrderNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(OrderNotificationService.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    /**
     * Listen for order status change events and send WebSocket notifications.
     *
     * @param event Order status changed event
     */
    @EventListener
    public void handleOrderStatusChange(OrderStatusChangedEvent event) {
        logger.info("Handling order status change: orderId={}, status={}",
                event.getOrderId(), event.getNewStatus());

        try {
            // Create notification payload
            Map<String, Object> notification = createNotificationPayload(event);

            // Send to topic for general subscribers
            String topicDestination = "/topic/order-updates";
            messagingTemplate.convertAndSend(topicDestination, notification);
            logger.info("Sent notification to topic: {}", topicDestination);

            // Send to specific user queue
            String userDestination = "/queue/order-updates";
            messagingTemplate.convertAndSendToUser(
                    event.getUserEmail(),
                    userDestination,
                    notification
            );
            logger.info("Sent notification to user: {} at {}", event.getUserEmail(), userDestination);

        } catch (Exception e) {
            logger.error("Failed to send WebSocket notification for order: {}", event.getOrderId(), e);
        }
    }

    /**
     * Create notification payload with order tracking details.
     *
     * @param event Order status changed event
     * @return Notification payload
     */
    private Map<String, Object> createNotificationPayload(OrderStatusChangedEvent event) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("orderId", event.getOrderId());
        payload.put("previousStatus", event.getOldStatus().toString());
        payload.put("currentStatus", event.getNewStatus().toString());
        payload.put("timestamp", LocalDateTime.now().format(DATE_FORMATTER));
        payload.put("message", createStatusMessage(event));
        payload.put("trackingNumber", event.getTrackingNumber());
        payload.put("carrier", event.getCarrier());

        if (event.getEstimatedDeliveryDate() != null) {
            payload.put("estimatedDeliveryDate",
                    event.getEstimatedDeliveryDate().format(DATE_FORMATTER));
        }

        return payload;
    }

    /**
     * Create human-readable status message.
     *
     * @param event Order status changed event
     * @return Status message
     */
    private String createStatusMessage(OrderStatusChangedEvent event) {
        OrderStatus newStatus = event.getNewStatus();

        return switch (newStatus) {
            case PENDING -> "Your order has been received and is being processed.";
            case CONFIRMED -> "Your order has been confirmed! We're preparing it for shipment.";
            case SHIPPED -> String.format(
                    "Your order has been shipped via %s! Tracking number: %s",
                    event.getCarrier() != null ? event.getCarrier() : "carrier",
                    event.getTrackingNumber() != null ? event.getTrackingNumber() : "N/A"
            );
            case DELIVERED -> "Your order has been delivered! We hope you enjoy your purchase.";
            case CANCELLED -> "Your order has been cancelled.";
            default -> "Your order status has been updated.";
        };
    }

    /**
     * Send custom notification to specific user.
     *
     * @param userEmail User email
     * @param orderId Order ID
     * @param message Custom message
     */
    public void sendCustomNotification(String userEmail, String orderId, String message) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("orderId", orderId);
        payload.put("message", message);
        payload.put("timestamp", LocalDateTime.now().format(DATE_FORMATTER));
        payload.put("type", "CUSTOM");

        messagingTemplate.convertAndSendToUser(userEmail, "/queue/order-updates", payload);
        logger.info("Sent custom notification to user: {}", userEmail);
    }

    /**
     * Broadcast system-wide notification.
     *
     * @param message Broadcast message
     */
    public void broadcastNotification(String message) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("message", message);
        payload.put("timestamp", LocalDateTime.now().format(DATE_FORMATTER));
        payload.put("type", "BROADCAST");

        messagingTemplate.convertAndSend("/topic/system-notifications", payload);
        logger.info("Broadcasted system notification");
    }
}
