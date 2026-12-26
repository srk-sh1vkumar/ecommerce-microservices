package com.ecommerce.product.service;

import com.ecommerce.product.entity.*;
import com.ecommerce.product.repository.InventoryAdjustmentRepository;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.repository.VendorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for managing inventory with stock tracking, vendor notifications,
 * and automatic reorder alerts.
 */
@Service
public class InventoryService {

    private static final Logger logger = LoggerFactory.getLogger(InventoryService.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private VendorRepository vendorRepository;

    @Autowired
    private InventoryAdjustmentRepository adjustmentRepository;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${spring.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${spring.mail.from:noreply@example.com}")
    private String fromEmail;

    @Value("${app.base-url:http://localhost:80}")
    private String baseUrl;

    /**
     * Adjust stock for a product (add or remove).
     *
     * @param productId Product ID
     * @param quantity Quantity to adjust (positive = add, negative = remove)
     * @param type Adjustment type
     * @param reason Reason for adjustment
     * @param referenceId Optional reference ID (order ID, etc.)
     * @param performedBy User who made the adjustment
     * @return Updated product
     */
    @Transactional
    public Product adjustStock(String productId, int quantity, AdjustmentType type,
                                String reason, String referenceId, String performedBy) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        return applyAdjustment(product, quantity, type, reason, referenceId, performedBy);
    }

    /**
     * Apply an adjustment to an already loaded product, saving any other changes made to it.
     */
    private Product applyAdjustment(Product product, int quantity, AdjustmentType type,
                                    String reason, String referenceId, String performedBy) {
        String productId = product.getId();
        logger.info("Adjusting stock for product: {} by {} units (type: {})",
                productId, quantity, type);

        int quantityBefore = product.getStockQuantity();
        int quantityAfter = quantityBefore + quantity;

        if (quantityAfter < 0) {
            throw new IllegalStateException(
                    String.format("Insufficient stock. Available: %d, Requested: %d",
                            quantityBefore, Math.abs(quantity)));
        }

        // Update product stock
        product.setStockQuantity(quantityAfter);

        // Update last restocked timestamp if adding stock
        if (quantity > 0 && type == AdjustmentType.RESTOCK) {
            product.setLastRestockedAt(LocalDateTime.now());
        }

        productRepository.save(product);

        // Record adjustment in audit trail
        InventoryAdjustment adjustment = new InventoryAdjustment(
                productId,
                product.getName(),
                type,
                quantityBefore,
                quantityAfter,
                reason
        );
        adjustment.setReferenceId(referenceId);
        adjustment.setReferenceType(referenceId != null ? "ORDER" : "MANUAL");
        adjustment.setPerformedBy(performedBy != null ? performedBy : "SYSTEM");
        adjustmentRepository.save(adjustment);

        // Check if stock is low and send vendor notification
        if (product.isLowStock()) {
            logger.warn("Low stock detected for product: {} (current: {}, reorder point: {})",
                    productId, quantityAfter, product.getReorderPoint());
            notifyVendorLowStock(product);
        }

        logger.info("Stock adjusted successfully: {} -> {} for product: {}",
                quantityBefore, quantityAfter, productId);

        return product;
    }

    /**
     * Reserve stock for pending order.
     *
     * @param productId Product ID
     * @param quantity Quantity to reserve
     * @param orderId Order ID
     * @return Updated product
     */
    @Transactional
    public Product reserveStock(String productId, int quantity, String orderId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        int available = product.getAvailableQuantity();
        if (available < quantity) {
            throw new IllegalStateException(
                    String.format("Insufficient available stock. Available: %d, Requested: %d",
                            available, quantity));
        }

        int currentReserved = product.getReservedQuantity() != null ? product.getReservedQuantity() : 0;
        product.setReservedQuantity(currentReserved + quantity);
        productRepository.save(product);

        // Record reservation in audit trail
        adjustStock(productId, 0, AdjustmentType.RESERVE,
                "Stock reserved for order", orderId, "SYSTEM");

        logger.info("Reserved {} units for product: {} (order: {})", quantity, productId, orderId);

        return product;
    }

    /**
     * Release reserved stock (order cancelled).
     *
     * @param productId Product ID
     * @param quantity Quantity to release
     * @param orderId Order ID
     * @return Updated product
     */
    @Transactional
    public Product releaseStock(String productId, int quantity, String orderId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        int currentReserved = product.getReservedQuantity() != null ? product.getReservedQuantity() : 0;
        if (currentReserved < quantity) {
            logger.warn("Attempting to release more stock than reserved. Reserved: {}, Releasing: {}",
                    currentReserved, quantity);
        }

        product.setReservedQuantity(Math.max(0, currentReserved - quantity));
        productRepository.save(product);

        // Record release in audit trail
        adjustStock(productId, 0, AdjustmentType.RELEASE,
                "Reserved stock released (order cancelled)", orderId, "SYSTEM");

        logger.info("Released {} units for product: {} (order: {})", quantity, productId, orderId);

        return product;
    }

    /**
     * Fulfill order (remove from stock and reserved).
     *
     * @param productId Product ID
     * @param quantity Quantity sold
     * @param orderId Order ID
     * @return Updated product
     */
    @Transactional
    public Product fulfillOrder(String productId, int quantity, String orderId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        // Reduce reserved quantity
        int currentReserved = product.getReservedQuantity() != null ? product.getReservedQuantity() : 0;
        product.setReservedQuantity(Math.max(0, currentReserved - quantity));

        // Reduce actual stock; saves the reserved quantity in the same write
        return applyAdjustment(product, -quantity, AdjustmentType.SALE,
                "Order fulfilled", orderId, "SYSTEM");
    }

    /**
     * Notify vendor of low stock via email.
     *
     * @param product Product with low stock
     */
    @Async
    public void notifyVendorLowStock(Product product) {
        if (!mailEnabled || mailSender == null) {
            logger.warn("Email notifications disabled - cannot notify vendor for product: {}",
                    product.getId());
            return;
        }

        if (product.getVendorId() == null) {
            logger.warn("No vendor assigned to product: {} - cannot send low stock notification",
                    product.getId());
            return;
        }

        Vendor vendor = vendorRepository.findById(product.getVendorId()).orElse(null);
        if (vendor == null || vendor.getStatus() != VendorStatus.ACTIVE) {
            logger.warn("Vendor not found or not active for product: {}", product.getId());
            return;
        }

        try {
            String subject = String.format("Low Stock Alert: %s (Reorder Required)", product.getName());
            String htmlBody = createVendorNotificationEmail(product, vendor);

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromEmail);
            helper.setTo(vendor.getEmail());
            helper.setSubject(subject);
            helper.setText(htmlBody, true);

            mailSender.send(message);
            logger.info("Low stock notification sent to vendor: {} for product: {}",
                    vendor.getEmail(), product.getId());

        } catch (MessagingException e) {
            logger.error("Failed to send low stock notification to vendor: {}",
                    vendor.getEmail(), e);
        }
    }

    /**
     * Create HTML email for vendor notification.
     *
     * @param product Product with low stock
     * @param vendor Vendor to notify
     * @return HTML email body
     */
    private String createVendorNotificationEmail(Product product, Vendor vendor) {
        int quantityNeeded = product.getReorderQuantity();
        int currentStock = product.getStockQuantity();
        int reorderPoint = product.getReorderPoint();

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>");
        html.append("<html>");
        html.append("<body style='font-family: Arial, sans-serif; line-height: 1.6;'>");
        html.append("<div style='max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #ddd;'>");

        // Header
        html.append("<div style='background-color: #FF6B6B; color: white; padding: 20px; text-align: center;'>");
        html.append("<h1 style='margin: 0;'>⚠️ Low Stock Alert</h1>");
        html.append("</div>");

        // Content
        html.append("<div style='padding: 20px;'>");
        html.append("<p>Dear ").append(vendor.getContactPerson()).append(",</p>");
        html.append("<p>This is an automated notification that the following product has reached its reorder point and requires restocking:</p>");

        // Product details
        html.append("<div style='background-color: #f5f5f5; padding: 15px; border-radius: 5px; margin: 20px 0;'>");
        html.append("<h3 style='margin-top: 0;'>Product Details</h3>");
        html.append("<p><strong>Product Name:</strong> ").append(product.getName()).append("</p>");
        html.append("<p><strong>Product ID:</strong> ").append(product.getId()).append("</p>");
        html.append("<p><strong>Current Stock:</strong> ").append(currentStock).append(" units</p>");
        html.append("<p><strong>Reorder Point:</strong> ").append(reorderPoint).append(" units</p>");
        html.append("<p><strong>Recommended Order Quantity:</strong> ").append(quantityNeeded).append(" units</p>");
        html.append("</div>");

        // Urgency indicator
        if (currentStock == 0) {
            html.append("<div style='background-color: #FFE5E5; padding: 15px; border-left: 4px solid #FF0000; margin: 20px 0;'>");
            html.append("<p style='margin: 0; color: #CC0000;'><strong>⚠️ URGENT: Product is OUT OF STOCK</strong></p>");
            html.append("</div>");
        } else if (currentStock <= reorderPoint / 2) {
            html.append("<div style='background-color: #FFF4E5; padding: 15px; border-left: 4px solid #FFA500; margin: 20px 0;'>");
            html.append("<p style='margin: 0; color: #CC6600;'><strong>⚠️ CRITICAL: Stock level critically low</strong></p>");
            html.append("</div>");
        }

        // Vendor info
        html.append("<h3>Vendor Information</h3>");
        html.append("<p><strong>Vendor:</strong> ").append(vendor.getName()).append("</p>");
        html.append("<p><strong>Payment Terms:</strong> ").append(vendor.getPaymentTerms() != null ? vendor.getPaymentTerms() : "Standard").append("</p>");
        html.append("<p><strong>Lead Time:</strong> ").append(vendor.getLeadTimeDays()).append(" days</p>");

        // Call to action
        html.append("<div style='text-align: center; margin: 30px 0;'>");
        html.append("<p>Please process this reorder request at your earliest convenience.</p>");
        html.append("<p style='font-size: 12px; color: #666;'>Generated: ").append(LocalDateTime.now().format(DATE_FORMATTER)).append("</p>");
        html.append("</div>");

        // Footer
        html.append("<div style='margin-top: 30px; padding-top: 20px; border-top: 1px solid #ddd; color: #666; font-size: 12px;'>");
        html.append("<p>This is an automated notification from our Inventory Management System.</p>");
        html.append("<p>If you have any questions, please contact our procurement team.</p>");
        html.append("</div>");

        html.append("</div>");  // content div
        html.append("</div>");  // container div
        html.append("</body>");
        html.append("</html>");

        return html.toString();
    }

    /**
     * Get products with low stock (scheduled task).
     */
    public List<Product> getLowStockProducts() {
        List<Product> allProducts = productRepository.findAll();
        List<Product> lowStockProducts = new ArrayList<>();

        for (Product product : allProducts) {
            if (product.isLowStock()) {
                lowStockProducts.add(product);
            }
        }

        logger.info("Found {} products with low stock", lowStockProducts.size());
        return lowStockProducts;
    }

    /**
     * Scheduled task to check for low stock and notify vendors.
     * Runs daily at 9 AM.
     */
    @Scheduled(cron = "0 0 9 * * *")
    public void scheduledLowStockCheck() {
        logger.info("Running scheduled low stock check...");

        List<Product> lowStockProducts = getLowStockProducts();

        for (Product product : lowStockProducts) {
            notifyVendorLowStock(product);
        }

        logger.info("Scheduled low stock check completed. Notified {} vendors", lowStockProducts.size());
    }

    /**
     * Get adjustment history for a product.
     *
     * @param productId Product ID
     * @param pageable Pagination parameters
     * @return Page of adjustments
     */
    public org.springframework.data.domain.Page<InventoryAdjustment> getProductAdjustments(
            String productId, org.springframework.data.domain.Pageable pageable) {
        return adjustmentRepository.findByProductIdOrderByTimestampDesc(productId, pageable);
    }

    /**
     * Get adjustments by type.
     *
     * @param type Adjustment type
     * @param pageable Pagination parameters
     * @return Page of adjustments
     */
    public org.springframework.data.domain.Page<InventoryAdjustment> getAdjustmentsByType(
            AdjustmentType type, org.springframework.data.domain.Pageable pageable) {
        return adjustmentRepository.findByType(type, pageable);
    }
}
