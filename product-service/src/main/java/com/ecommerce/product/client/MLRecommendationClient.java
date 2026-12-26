package com.ecommerce.product.client;

import com.ecommerce.product.dto.MLRecommendationRequest;
import com.ecommerce.product.dto.MLRecommendationResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Feign client for ML Recommendation Service.
 * Communicates with Python/FastAPI microservice on port 8089.
 *
 * Features circuit breaker pattern for resilience:
 * - Falls back to ECOM-031 algorithms on failure
 * - Configurable timeout (1000ms default)
 * - Fast fail for better user experience
 */
@FeignClient(
    name = "ml-recommendation-service",
    url = "${ml.service.url:http://localhost:8089}",
    configuration = MLRecommendationClientConfig.class
)
public interface MLRecommendationClient {

    /**
     * Get NCF (Neural Collaborative Filtering) recommendations.
     *
     * @param request Request containing user email and optional filters
     * @return ML-based recommendations with scores
     */
    @PostMapping("/api/v1/ncf/predict")
    MLRecommendationResponse getNCFRecommendations(@RequestBody MLRecommendationRequest request);

    /**
     * Get sequence-based recommendations (LSTM/GRU).
     *
     * @param request Request with user's recent browsing history
     * @return Next products predicted by sequence model
     */
    @PostMapping("/api/v1/sequence/predict")
    MLRecommendationResponse getSequenceRecommendations(@RequestBody MLRecommendationRequest request);

    /**
     * Check ML service health.
     *
     * @return Health status
     */
    @org.springframework.web.bind.annotation.GetMapping("/health")
    java.util.Map<String, Object> checkHealth();
}
