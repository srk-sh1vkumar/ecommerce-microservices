package com.ecommerce.cart.service;

import com.ecommerce.cart.entity.CartItem;
import com.ecommerce.cart.dto.AddToCartRequest;

import java.math.BigDecimal;
import java.util.List;

/**
 * Cart Service interface for better abstraction and testability.
 * Defines all cart management operations.
 */
public interface ICartService {

    /**
     * Get all cart items for a user
     */
    List<CartItem> getCartItems(String userEmail);

    /**
     * Add item to cart
     */
    CartItem addToCart(AddToCartRequest request);

    /**
     * Update cart item quantity
     */
    CartItem updateCartItemQuantity(String userEmail, String productId, Integer quantity);

    /**
     * Remove item from cart
     */
    void removeFromCart(String userEmail, String productId);

    /**
     * Clear all items from user's cart
     */
    void clearCart(String userEmail);

    /**
     * Calculate total price of all items in cart
     */
    BigDecimal getCartTotal(String userEmail);
}
