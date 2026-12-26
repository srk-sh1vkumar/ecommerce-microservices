package com.ecommerce.product.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Stores pre-computed product recommendations for efficient retrieval.
 * Recommendations are generated offline and cached here for real-time serving.
 */
@Document(collection = "product_recommendations")
@CompoundIndexes({
    @CompoundIndex(name = "product_strategy_idx", def = "{'productId': 1, 'strategy': 1}"),
    @CompoundIndex(name = "user_strategy_idx", def = "{'userEmail': 1, 'strategy': 1}")
})
public class ProductRecommendation {

    @Id
    private String id;

    // For product-based recommendations (frequently bought together, similar products)
    @Indexed
    private String productId;

    // For user-based recommendations (personalized)
    @Indexed
    private String userEmail;

    // Recommendation strategy used
    private RecommendationStrategy strategy;

    // Recommended product IDs with scores
    private List<RecommendedItem> recommendedItems;

    // Metadata
    private LocalDateTime generatedAt;
    private LocalDateTime expiresAt;
    private Integer confidenceScore;  // 0-100

    public ProductRecommendation() {
        this.generatedAt = LocalDateTime.now();
        this.recommendedItems = new ArrayList<>();
    }

    public ProductRecommendation(String productId, RecommendationStrategy strategy) {
        this();
        this.productId = productId;
        this.strategy = strategy;
    }

    public ProductRecommendation(String userEmail, String productId, RecommendationStrategy strategy) {
        this();
        this.userEmail = userEmail;
        this.productId = productId;
        this.strategy = strategy;
    }

    // Nested class for recommended items with scores
    public static class RecommendedItem {
        private String productId;
        private Double score;
        private String reason;  // Why this was recommended

        public RecommendedItem() {}

        public RecommendedItem(String productId, Double score, String reason) {
            this.productId = productId;
            this.score = score;
            this.reason = reason;
        }

        public String getProductId() {
            return productId;
        }

        public void setProductId(String productId) {
            this.productId = productId;
        }

        public Double getScore() {
            return score;
        }

        public void setScore(Double score) {
            this.score = score;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public RecommendationStrategy getStrategy() {
        return strategy;
    }

    public void setStrategy(RecommendationStrategy strategy) {
        this.strategy = strategy;
    }

    public List<RecommendedItem> getRecommendedItems() {
        return recommendedItems;
    }

    public void setRecommendedItems(List<RecommendedItem> recommendedItems) {
        this.recommendedItems = recommendedItems;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Integer getConfidenceScore() {
        return confidenceScore;
    }

    public void setConfidenceScore(Integer confidenceScore) {
        this.confidenceScore = confidenceScore;
    }
}
