package com.ecommerce.product.dto;

import java.util.List;

/**
 * Response DTO from ML Recommendation Service.
 * Contains recommended product IDs with scores.
 */
public class MLRecommendationResponse {

    private List<RecommendedItem> recommendations;
    private String modelVersion;
    private Double latencyMs;

    public MLRecommendationResponse() {
    }

    public MLRecommendationResponse(List<RecommendedItem> recommendations, String modelVersion, Double latencyMs) {
        this.recommendations = recommendations;
        this.modelVersion = modelVersion;
        this.latencyMs = latencyMs;
    }

    // Getters and Setters
    public List<RecommendedItem> getRecommendations() {
        return recommendations;
    }

    public void setRecommendations(List<RecommendedItem> recommendations) {
        this.recommendations = recommendations;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public void setModelVersion(String modelVersion) {
        this.modelVersion = modelVersion;
    }

    public Double getLatencyMs() {
        return latencyMs;
    }

    public void setLatencyMs(Double latencyMs) {
        this.latencyMs = latencyMs;
    }

    /**
     * Inner class representing a single recommended item.
     */
    public static class RecommendedItem {
        private String productId;
        private Double score;
        private String reason;

        public RecommendedItem() {
        }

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
}
