package com.ecommerce.product.client;

import feign.Request;
import feign.Retryer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Configuration for ML Recommendation Service Feign client.
 * Sets aggressive timeouts for fast failure and fallback to ECOM-031.
 */
@Configuration
public class MLRecommendationClientConfig {

    /**
     * Configure request timeout.
     * ML service should respond within 1 second, otherwise fallback.
     */
    @Bean
    public Request.Options requestOptions() {
        return new Request.Options(
            1000, TimeUnit.MILLISECONDS,  // Connect timeout
            1000, TimeUnit.MILLISECONDS,  // Read timeout
            true  // Follow redirects
        );
    }

    /**
     * Configure retry strategy.
     * No retries - fail fast and use fallback instead.
     */
    @Bean
    public Retryer retryer() {
        return Retryer.NEVER_RETRY;
    }
}
