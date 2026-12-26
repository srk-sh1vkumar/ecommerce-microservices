package com.ecommerce.product.dto;

import java.util.List;

/**
 * Request DTO for ML Recommendation Service.
 * Used to request recommendations from the ML service.
 */
public class MLRecommendationRequest {

    private String userEmail;
    private List<String> candidateProductIds;  // Optional: filter candidates
    private Integer topK;  // Number of recommendations

    public MLRecommendationRequest() {
    }

    public MLRecommendationRequest(String userEmail, Integer topK) {
        this.userEmail = userEmail;
        this.topK = topK;
    }

    public MLRecommendationRequest(String userEmail, List<String> candidateProductIds, Integer topK) {
        this.userEmail = userEmail;
        this.candidateProductIds = candidateProductIds;
        this.topK = topK;
    }

    // Getters and Setters
    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public List<String> getCandidateProductIds() {
        return candidateProductIds;
    }

    public void setCandidateProductIds(List<String> candidateProductIds) {
        this.candidateProductIds = candidateProductIds;
    }

    public Integer getTopK() {
        return topK;
    }

    public void setTopK(Integer topK) {
        this.topK = topK;
    }
}
