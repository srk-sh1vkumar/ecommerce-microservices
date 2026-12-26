package com.ecommerce.product.entity;

/**
 * Different recommendation strategies/algorithms used to generate recommendations.
 */
public enum RecommendationStrategy {
    FREQUENTLY_BOUGHT_TOGETHER,  // Products often purchased together
    SIMILAR_PRODUCTS,             // Content-based similarity (category, attributes)
    COLLABORATIVE_FILTERING,      // User-based collaborative filtering
    TRENDING,                     // Currently trending/popular products
    RECENTLY_VIEWED,              // User's browsing history
    PERSONALIZED                  // Hybrid personalized recommendations
}
