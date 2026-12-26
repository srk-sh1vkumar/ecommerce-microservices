package com.ecommerce.order.service;

import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.service.OrderTrackingService.OrderStatusChangedEvent;
import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.time.format.DateTimeFormatter;

/**
 * Service for sending SMS notifications via Twilio.
 * Listens to OrderStatusChangedEvent and sends SMS to customers.
 */
@Service
public class SmsNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(SmsNotificationService.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    @Value("${twilio.account.sid:}")
    private String twilioAccountSid;

    @Value("${twilio.auth.token:}")
    private String twilioAuthToken;

    @Value("${twilio.phone.number:}")
    private String twilioPhoneNumber;

    @Value("${twilio.enabled:false}")
    private boolean twilioEnabled;

    @PostConstruct
    public void initialize() {
        if (twilioEnabled && twilioAccountSid != null && !twilioAccountSid.isEmpty()) {
            try {
                Twilio.init(twilioAccountSid, twilioAuthToken);
                logger.info("Twilio SMS service initialized successfully");
            } catch (Exception e) {
                logger.error("Failed to initialize Twilio SMS service", e);
                twilioEnabled = false;
            }
        } else {
            logger.warn("Twilio SMS service is disabled or not configured");
        }
    }

    /**
     * Listen for order status change events and send SMS notifications.
     *
     * @param event Order status changed event
     */
    @Async
    @EventListener
    public void handleOrderStatusChange(OrderStatusChangedEvent event) {
        if (!twilioEnabled) {
            logger.debug("SMS notifications disabled - skipping for order: {}", event.getOrderId());
            return;
        }

        // Only send SMS for specific status changes
        OrderStatus status = event.getNewStatus();
        if (status == OrderStatus.CONFIRMED || status == OrderStatus.SHIPPED ||
            status == OrderStatus.DELIVERED || status == OrderStatus.CANCELLED) {

            // In production, fetch phone number from user profile
            // For now, assume userEmail contains phone or use a test number
            String phoneNumber = extractPhoneNumber(event.getUserEmail());

            if (phoneNumber != null && !phoneNumber.isEmpty()) {
                sendStatusUpdateSms(phoneNumber, event);
            }
        }
    }

    /**
     * Send SMS notification for order status update.
     *
     * @param phoneNumber Customer phone number
     * @param event Order status changed event
     */
    public void sendStatusUpdateSms(String phoneNumber, OrderStatusChangedEvent event) {
        try {
            String messageBody = createSmsMessage(event);

            Message message = Message.creator(
                    new PhoneNumber(phoneNumber),
                    new PhoneNumber(twilioPhoneNumber),
                    messageBody
            ).create();

            logger.info("SMS sent successfully - SID: {}, to: {}, orderId: {}",
                    message.getSid(), phoneNumber, event.getOrderId());

        } catch (Exception e) {
            logger.error("Failed to send SMS for order: {} to: {}",
                    event.getOrderId(), phoneNumber, e);
        }
    }

    /**
     * Create SMS message body based on order status.
     *
     * @param event Order status changed event
     * @return SMS message body
     */
    private String createSmsMessage(OrderStatusChangedEvent event) {
        OrderStatus status = event.getNewStatus();
        String orderId = event.getOrderId();

        return switch (status) {
            case CONFIRMED -> String.format(
                    "Your order #%s has been confirmed! We're preparing it for shipment. " +
                    "Track your order at: https://example.com/track/%s",
                    orderId, orderId
            );

            case SHIPPED -> {
                String trackingInfo = event.getTrackingNumber() != null
                        ? String.format("Tracking: %s via %s. ",
                        event.getTrackingNumber(),
                        event.getCarrier() != null ? event.getCarrier() : "carrier")
                        : "";

                String deliveryDate = event.getEstimatedDeliveryDate() != null
                        ? String.format("Est. delivery: %s. ",
                        event.getEstimatedDeliveryDate().format(DATE_FORMATTER))
                        : "";

                yield String.format(
                        "Your order #%s has been shipped! %s%sTrack at: https://example.com/track/%s",
                        orderId, trackingInfo, deliveryDate, orderId
                );
            }

            case DELIVERED -> String.format(
                    "Your order #%s has been delivered! We hope you enjoy your purchase. " +
                    "Please leave a review at: https://example.com/review/%s",
                    orderId, orderId
            );

            case CANCELLED -> String.format(
                    "Your order #%s has been cancelled. " +
                    "If you have questions, contact us at support@example.com",
                    orderId
            );

            default -> String.format(
                    "Order #%s status update: %s. Track at: https://example.com/track/%s",
                    orderId, status.toString(), orderId
            );
        };
    }

    /**
     * Send custom SMS to customer.
     *
     * @param phoneNumber Customer phone number
     * @param orderId Order ID
     * @param message Custom message
     */
    public void sendCustomSms(String phoneNumber, String orderId, String message) {
        if (!twilioEnabled) {
            logger.warn("SMS service disabled - cannot send custom SMS");
            return;
        }

        try {
            String fullMessage = String.format("Order #%s: %s", orderId, message);

            Message twilioMessage = Message.creator(
                    new PhoneNumber(phoneNumber),
                    new PhoneNumber(twilioPhoneNumber),
                    fullMessage
            ).create();

            logger.info("Custom SMS sent - SID: {}, to: {}, orderId: {}",
                    twilioMessage.getSid(), phoneNumber, orderId);

        } catch (Exception e) {
            logger.error("Failed to send custom SMS for order: {} to: {}",
                    orderId, phoneNumber, e);
        }
    }

    /**
     * Extract phone number from user email or profile.
     * In production, this should query the user service for phone number.
     *
     * @param userEmail User email
     * @return Phone number in E.164 format (e.g., +1234567890)
     */
    private String extractPhoneNumber(String userEmail) {
        // TODO: Query user service to get actual phone number
        // For now, return null to skip SMS (implement when user service has phone numbers)
        logger.debug("Phone number extraction not implemented - skipping SMS for user: {}", userEmail);
        return null;
    }

    /**
     * Check if Twilio is enabled and configured.
     *
     * @return true if SMS service is available
     */
    public boolean isEnabled() {
        return twilioEnabled;
    }
}
