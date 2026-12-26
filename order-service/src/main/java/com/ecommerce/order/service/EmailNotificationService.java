package com.ecommerce.order.service;

import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.service.OrderTrackingService.OrderStatusChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.time.format.DateTimeFormatter;

/**
 * Service for sending email notifications with tracking links.
 * Listens to OrderStatusChangedEvent and sends HTML emails to customers.
 */
@Service
public class EmailNotificationService {

    private static final Logger logger = LoggerFactory.getLogger(EmailNotificationService.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("EEEE, MMMM dd, yyyy 'at' hh:mm a");

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${spring.mail.from:noreply@example.com}")
    private String fromEmail;

    @Value("${app.base-url:http://localhost:80}")
    private String baseUrl;

    /**
     * Listen for order status change events and send email notifications.
     *
     * @param event Order status changed event
     */
    @Async
    @EventListener
    public void handleOrderStatusChange(OrderStatusChangedEvent event) {
        if (!mailEnabled || mailSender == null) {
            logger.debug("Email notifications disabled - skipping for order: {}", event.getOrderId());
            return;
        }

        try {
            String emailBody = createHtmlEmail(event);
            String subject = createEmailSubject(event);

            sendEmail(event.getUserEmail(), subject, emailBody);

        } catch (Exception e) {
            logger.error("Failed to send email notification for order: {}", event.getOrderId(), e);
        }
    }

    /**
     * Send HTML email to customer.
     *
     * @param toEmail Recipient email
     * @param subject Email subject
     * @param htmlBody HTML email body
     */
    public void sendEmail(String toEmail, String subject, String htmlBody) {
        if (!mailEnabled || mailSender == null) {
            logger.warn("Email service disabled - cannot send email");
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);  // true = HTML

            mailSender.send(message);
            logger.info("Email sent successfully to: {} - Subject: {}", toEmail, subject);

        } catch (MessagingException | MailException e) {
            logger.error("Failed to send email to: {}", toEmail, e);
            throw new RuntimeException("Failed to send email", e);
        }
    }

    /**
     * Create email subject based on order status.
     *
     * @param event Order status changed event
     * @return Email subject
     */
    private String createEmailSubject(OrderStatusChangedEvent event) {
        OrderStatus status = event.getNewStatus();

        return switch (status) {
            case CONFIRMED -> String.format("Order #%s Confirmed! 🎉", event.getOrderId());
            case SHIPPED -> String.format("Order #%s Shipped! 📦", event.getOrderId());
            case DELIVERED -> String.format("Order #%s Delivered! ✅", event.getOrderId());
            case CANCELLED -> String.format("Order #%s Cancelled", event.getOrderId());
            default -> String.format("Order #%s Status Update", event.getOrderId());
        };
    }

    /**
     * Create HTML email body with tracking links.
     *
     * @param event Order status changed event
     * @return HTML email body
     */
    private String createHtmlEmail(OrderStatusChangedEvent event) {
        OrderStatus status = event.getNewStatus();
        String orderId = event.getOrderId();
        String trackingUrl = baseUrl + "/track/" + orderId;

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>");
        html.append("<html>");
        html.append("<head><meta charset='UTF-8'></head>");
        html.append("<body style='font-family: Arial, sans-serif; line-height: 1.6; color: #333;'>");
        html.append("<div style='max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #ddd; border-radius: 5px;'>");

        // Header
        html.append("<div style='background-color: #4CAF50; color: white; padding: 20px; text-align: center; border-radius: 5px 5px 0 0;'>");
        html.append("<h1 style='margin: 0;'>").append(getStatusHeading(status)).append("</h1>");
        html.append("</div>");

        // Content
        html.append("<div style='padding: 20px;'>");
        html.append("<p>Hello,</p>");
        html.append("<p>").append(getStatusMessage(event)).append("</p>");

        // Order details
        html.append("<div style='background-color: #f5f5f5; padding: 15px; border-radius: 5px; margin: 20px 0;'>");
        html.append("<h3 style='margin-top: 0;'>Order Details</h3>");
        html.append("<p><strong>Order ID:</strong> ").append(orderId).append("</p>");
        html.append("<p><strong>Status:</strong> ").append(status.toString()).append("</p>");

        // Tracking information for SHIPPED orders
        if (status == OrderStatus.SHIPPED && event.getTrackingNumber() != null) {
            html.append("<p><strong>Tracking Number:</strong> ").append(event.getTrackingNumber()).append("</p>");
            if (event.getCarrier() != null) {
                html.append("<p><strong>Carrier:</strong> ").append(event.getCarrier()).append("</p>");
            }
            if (event.getEstimatedDeliveryDate() != null) {
                html.append("<p><strong>Estimated Delivery:</strong> ")
                    .append(event.getEstimatedDeliveryDate().format(DATE_FORMATTER))
                    .append("</p>");
            }
        }

        html.append("</div>");

        // Call-to-action button
        html.append("<div style='text-align: center; margin: 30px 0;'>");
        html.append("<a href='").append(trackingUrl).append("' ")
            .append("style='background-color: #4CAF50; color: white; padding: 15px 30px; ")
            .append("text-decoration: none; border-radius: 5px; display: inline-block; font-weight: bold;'>")
            .append(getCtaText(status))
            .append("</a>");
        html.append("</div>");

        // Additional links for DELIVERED orders
        if (status == OrderStatus.DELIVERED) {
            html.append("<div style='text-align: center; margin: 20px 0;'>");
            html.append("<p>Enjoying your purchase?</p>");
            html.append("<a href='").append(baseUrl).append("/review/").append(orderId).append("' ")
                .append("style='color: #4CAF50; text-decoration: none;'>Leave a Review</a>");
            html.append("</div>");
        }

        // Footer
        html.append("<div style='margin-top: 30px; padding-top: 20px; border-top: 1px solid #ddd; color: #666; font-size: 12px;'>");
        html.append("<p>If you have any questions, please contact our support team.</p>");
        html.append("<p>Thank you for shopping with us!</p>");
        html.append("</div>");

        html.append("</div>");  // content div
        html.append("</div>");  // container div
        html.append("</body>");
        html.append("</html>");

        return html.toString();
    }

    /**
     * Get status heading for email.
     */
    private String getStatusHeading(OrderStatus status) {
        return switch (status) {
            case CONFIRMED -> "Order Confirmed!";
            case SHIPPED -> "Your Order is On Its Way!";
            case DELIVERED -> "Order Delivered!";
            case CANCELLED -> "Order Cancelled";
            default -> "Order Status Update";
        };
    }

    /**
     * Get status message for email.
     */
    private String getStatusMessage(OrderStatusChangedEvent event) {
        OrderStatus status = event.getNewStatus();

        return switch (status) {
            case CONFIRMED -> "Great news! Your order has been confirmed and we're preparing it for shipment. " +
                    "You'll receive another notification once your order ships.";

            case SHIPPED -> "Your order has been shipped and is on its way to you! " +
                    "You can track your package using the tracking information below.";

            case DELIVERED -> "Your order has been successfully delivered! " +
                    "We hope you enjoy your purchase. Please take a moment to leave a review and let us know how we did.";

            case CANCELLED -> "Your order has been cancelled. If you didn't request this cancellation or have any questions, " +
                    "please contact our support team.";

            default -> "Your order status has been updated. Please check the details below.";
        };
    }

    /**
     * Get call-to-action button text.
     */
    private String getCtaText(OrderStatus status) {
        return switch (status) {
            case DELIVERED -> "View Order Details";
            default -> "Track Your Order";
        };
    }

    /**
     * Send custom email notification.
     *
     * @param toEmail Recipient email
     * @param orderId Order ID
     * @param subject Email subject
     * @param message Email message
     */
    public void sendCustomNotification(String toEmail, String orderId, String subject, String message) {
        String trackingUrl = baseUrl + "/track/" + orderId;

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>");
        html.append("<html>");
        html.append("<body style='font-family: Arial, sans-serif;'>");
        html.append("<div style='max-width: 600px; margin: 0 auto; padding: 20px;'>");
        html.append("<p>").append(message).append("</p>");
        html.append("<p><a href='").append(trackingUrl).append("'>Track your order</a></p>");
        html.append("<p>Order ID: ").append(orderId).append("</p>");
        html.append("</div>");
        html.append("</body>");
        html.append("</html>");

        sendEmail(toEmail, subject, html.toString());
    }

    /**
     * Check if email service is enabled.
     *
     * @return true if email service is available
     */
    public boolean isEnabled() {
        return mailEnabled && mailSender != null;
    }
}
