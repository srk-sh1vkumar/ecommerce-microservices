package com.ecommerce.product.entity;

/**
 * Types of user actions tracked for personalized recommendations.
 */
public enum ActionType {
    VIEW,           // User viewed product details
    ADD_TO_CART,    // User added product to cart
    REMOVE_FROM_CART, // User removed product from cart
    PURCHASE,       // User completed purchase
    WISHLIST,       // User added to wishlist
    SEARCH,         // User searched for product
    CLICK           // User clicked on product in search/recommendations
}
