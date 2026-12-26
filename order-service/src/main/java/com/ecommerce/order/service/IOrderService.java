package com.ecommerce.order.service;

import com.ecommerce.order.entity.Order;
import com.ecommerce.order.dto.CheckoutRequest;

import java.util.List;

/**
 * Order Service interface for better abstraction and testability.
 * Defines all order management operations.
 */
public interface IOrderService {

    /**
     * Process checkout and create order
     */
    Order checkout(CheckoutRequest request);

    /**
     * Get order history for a user
     */
    List<Order> getOrderHistory(String userEmail);

    /**
     * Get order by ID
     */
    Order getOrderById(String orderId);

    /**
     * Refund an order
     */
    String refundOrder(String orderId);

    /**
     * Verify if a user has purchased a specific product
     */
    boolean verifyPurchase(String userEmail, String productId);
}
