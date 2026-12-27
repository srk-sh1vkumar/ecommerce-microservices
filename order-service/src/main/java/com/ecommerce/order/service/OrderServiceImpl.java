package com.ecommerce.order.service;

import com.ecommerce.common.constants.SecurityConstants;
import com.ecommerce.common.metrics.MetricsService;
import com.ecommerce.common.util.JwtUtil;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.dto.CartItemDTO;
import com.ecommerce.order.dto.CheckoutRequest;
import com.ecommerce.order.dto.PaymentRequest;
import com.ecommerce.order.dto.PaymentResponse;
import com.ecommerce.order.client.CartServiceClient;
import com.ecommerce.order.client.ProductServiceClient;
import com.ecommerce.order.client.NotificationServiceClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class OrderServiceImpl implements IOrderService {

    private static final Logger logger = LoggerFactory.getLogger(OrderServiceImpl.class);

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CartServiceClient cartServiceClient;

    @Autowired
    private ProductServiceClient productServiceClient;

    @Autowired
    private MetricsService metricsService;

    @Autowired
    private NotificationServiceClient notificationServiceClient;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    @CacheEvict(value = {"userOrders", "ordersByStatus"}, allEntries = true)
    @Transactional
    public Order checkout(CheckoutRequest request) {
        long startTime = System.currentTimeMillis();

        try {
            List<CartItemDTO> cartItems = cartServiceClient.getCartItems(request.getUserEmail());

            if (cartItems.isEmpty()) {
                metricsService.incrementOrdersFailed();
                throw new RuntimeException("Cart is empty");
            }

        BigDecimal totalAmount = cartItems.stream()
                .map(item -> item.getProductPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Create order BEFORE reserving stock (need order ID)
        Order order = new Order(request.getUserEmail(), totalAmount, request.getShippingAddress());
        order = orderRepository.save(order);

        // Reserve stock for each product (new inventory management approach)
        List<CartItemDTO> reservedItems = new ArrayList<>();
        try {
            for (CartItemDTO item : cartItems) {
                ProductServiceClient.ReservationRequest reservationRequest =
                        new ProductServiceClient.ReservationRequest(item.getQuantity(), order.getId());

                productServiceClient.reserveStock(item.getProductId(), reservationRequest);
                reservedItems.add(item);

                logger.info("Reserved {} units of product {} for order {}",
                        item.getQuantity(), item.getProductId(), order.getId());
            }
        } catch (Exception e) {
            logger.error("Failed to reserve stock for order: {}. Error: {}", order.getId(), e.getMessage());

            // Release only what was reserved; the rest may belong to other orders
            releaseReservedStock(reservedItems, order.getId());
            cancelOrder(order);

            metricsService.incrementOrdersFailed();
            throw new RuntimeException("Insufficient stock: " + e.getMessage());
        }

        // Build order items
        List<OrderItem> orderItems = new ArrayList<>();
        for (CartItemDTO cartItem : cartItems) {
            OrderItem orderItem = new OrderItem(
                    cartItem.getProductId(),
                    cartItem.getProductName(),
                    cartItem.getProductPrice(),
                    cartItem.getQuantity()
            );
            orderItems.add(orderItem);
        }
        order.setOrderItems(orderItems);

        // Process payment
        PaymentResponse paymentResponse = null;
        try {
            PaymentRequest paymentRequest = new PaymentRequest(
                order.getId(),
                totalAmount,
                request.getUserEmail()
            );
            paymentService.validatePaymentRequest(paymentRequest);
            paymentResponse = paymentService.createPaymentIntent(paymentRequest);

            if (!paymentResponse.isSuccess()) {
                logger.error("Payment failed for order: {}. Status: {}",
                           order.getId(), paymentResponse.getStatus());
                throw new RuntimeException("Payment failed: " + paymentResponse.getStatus());
            }

            // Store payment information in order
            order.setPaymentIntentId(paymentResponse.getTransactionId());
            order.setPaymentStatus(paymentResponse.getStatus());
            order.setPaymentDate(LocalDateTime.now());

            logger.info("Payment successful for order: {}. Transaction ID: {}",
                       order.getId(), paymentResponse.getTransactionId());

            // Fulfill order - reduce actual stock and reserved quantity
            fulfillOrderStock(cartItems, order.getId());

        } catch (Exception e) {
            logger.error("Payment processing failed for order: {}. Error: {}",
                        order.getId(), e.getMessage());

            // Release reserved stock (payment failed)
            releaseReservedStock(reservedItems, order.getId());
            cancelOrder(order);

            metricsService.incrementOrdersFailed();
            throw new RuntimeException("Payment failed: " + e.getMessage(), e);
        }

        // Save the payment details before calling another service that could fail
        Order savedOrder = orderRepository.save(order);

        // The customer has paid, so a cart failure must not fail the checkout
        try {
            cartServiceClient.clearCart(request.getUserEmail());
        } catch (Exception e) {
            logger.error("Failed to clear cart after order: {}. Error: {}",
                        savedOrder.getId(), e.getMessage());
        }

        // Record successful checkout
        metricsService.incrementOrdersPlaced();
        long duration = System.currentTimeMillis() - startTime;
        metricsService.recordCheckoutDuration(duration, TimeUnit.MILLISECONDS);

        // Send order confirmation email asynchronously
        sendOrderConfirmationEmailAsync(savedOrder, request.getUserEmail());

        return savedOrder;
        } catch (Exception e) {
            metricsService.incrementOrdersFailed();
            throw e;
        }
    }

    /**
     * Sends order confirmation email asynchronously.
     * Email sending failures do not affect order processing.
     *
     * @param order The created order
     * @param userEmail Customer's email address
     */
    @Async
    protected void sendOrderConfirmationEmailAsync(Order order, String userEmail) {
        try {
            // Extract user's first name from email (or could call user-service)
            String userName = userEmail.substring(0, userEmail.indexOf('@'));

            // Format order items for email
            StringBuilder orderItemsText = new StringBuilder();
            for (OrderItem item : order.getOrderItems()) {
                orderItemsText.append(String.format("%s x%d - $%s\n",
                    item.getProductName(),
                    item.getQuantity(),
                    item.getProductPrice().multiply(BigDecimal.valueOf(item.getQuantity()))));
            }

            notificationServiceClient.sendOrderConfirmation(
                userEmail,
                userName,
                order.getId(),
                "$" + order.getTotalAmount().toString(),
                orderItemsText.toString()
            );

            logger.info("Order confirmation email sent successfully for order: {}", order.getId());
        } catch (Exception e) {
            // Log error but don't fail order processing
            logger.error("Failed to send order confirmation email for order: {}. Error: {}",
                        order.getId(), e.getMessage());
        }
    }

    @Override
    @Cacheable(value = "userOrders", key = "#userEmail")
    public List<Order> getOrderHistory(String userEmail) {
        return orderRepository.findByUserEmailOrderByOrderDateDesc(userEmail);
    }

    @Override
    @Cacheable(value = "order", key = "#orderId")
    public Order getOrderById(String orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));
    }

    /**
     * Mark an order as cancelled after a failed checkout.
     * A failure here is logged so that it does not hide the original error.
     */
    private void cancelOrder(Order order) {
        try {
            order.setStatus(OrderStatus.CANCELLED);
            orderRepository.save(order);
        } catch (Exception e) {
            logger.error("Failed to cancel order: {}. Error: {}", order.getId(), e.getMessage());
        }
    }

    /**
     * Release stock reserved for an order.
     * Called when order creation or payment fails.
     *
     * @param cartItems Items whose stock was reserved
     * @param orderId Order ID
     */
    private void releaseReservedStock(List<CartItemDTO> cartItems, String orderId) {
        logger.warn("Releasing reserved stock for order: {}", orderId);

        for (CartItemDTO item : cartItems) {
            try {
                ProductServiceClient.ReservationRequest releaseRequest =
                        new ProductServiceClient.ReservationRequest(item.getQuantity(), orderId);

                productServiceClient.releaseStock(item.getProductId(), releaseRequest);

                logger.info("Released {} units of product {} for order {}",
                        item.getQuantity(), item.getProductId(), orderId);
            } catch (Exception e) {
                logger.error("Failed to release stock for product: {}. Error: {}",
                        item.getProductId(), e.getMessage());
                // Continue releasing other products even if one fails
            }
        }
    }

    /**
     * Fulfill order by reducing actual stock and reserved quantities.
     * Called after successful payment.
     *
     * @param cartItems List of cart items
     * @param orderId Order ID
     */
    private void fulfillOrderStock(List<CartItemDTO> cartItems, String orderId) {
        logger.info("Fulfilling stock for order: {}", orderId);

        // Customers may not reduce stock, so this call is made as order-service itself
        String serviceAuthorization = "Bearer "
                + jwtUtil.generateTokenWithRole("order-service", SecurityConstants.SERVICE_ROLE);

        for (CartItemDTO item : cartItems) {
            try {
                ProductServiceClient.ReservationRequest fulfillRequest =
                        new ProductServiceClient.ReservationRequest(item.getQuantity(), orderId);

                Map<String, Object> result = productServiceClient.fulfillOrder(
                        item.getProductId(), fulfillRequest, serviceAuthorization);

                logger.info("Fulfilled {} units of product {} for order {}. Is low stock: {}",
                        item.getQuantity(), item.getProductId(), orderId, result.get("isLowStock"));

                // Log warning if product is now low stock
                if (Boolean.TRUE.equals(result.get("isLowStock"))) {
                    logger.warn("Product {} is now low stock after fulfilling order {}",
                            item.getProductId(), orderId);
                }
            } catch (Exception e) {
                logger.error("Failed to fulfill stock for product: {}. Error: {}",
                        item.getProductId(), e.getMessage());
                // This is critical - we should alert operations team
                // In production, trigger alert for manual intervention
            }
        }
    }

    @Override
    public String refundOrder(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));

        if (order.getPaymentIntentId() == null) {
            throw new RuntimeException("No payment found for order");
        }

        try {
            String refundId = paymentService.refundPayment(order.getPaymentIntentId(), order.getTotalAmount());
            logger.info("Refund processed for order: {}. Refund ID: {}", orderId, refundId);
            return refundId;
        } catch (Exception e) {
            logger.error("Refund failed for order: {}. Error: {}", orderId, e.getMessage());
            throw new RuntimeException("Refund processing failed", e);
        }
    }

    @Override
    public boolean verifyPurchase(String userEmail, String productId) {
        List<Order> userOrders = orderRepository.findByUserEmailOrderByOrderDateDesc(userEmail);

        for (Order order : userOrders) {
            if (order.getOrderItems() != null) {
                for (OrderItem item : order.getOrderItems()) {
                    if (productId.equals(item.getProductId())) {
                        logger.info("Verified purchase: User {} bought product {}", userEmail, productId);
                        return true;
                    }
                }
            }
        }

        logger.info("No purchase verified: User {} has not bought product {}", userEmail, productId);
        return false;
    }
}
