package com.ecommerce.product.repository;

import com.ecommerce.product.entity.ProductRecommendation;
import com.ecommerce.product.entity.RecommendationStrategy;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for pre-computed product recommendations.
 */
@Repository
public interface ProductRecommendationRepository extends MongoRepository<ProductRecommendation, String> {

    /**
     * Find recommendations for a specific product and strategy.
     */
    Optional<ProductRecommendation> findByProductIdAndStrategy(String productId, RecommendationStrategy strategy);

    /**
     * Find personalized recommendations for a user and strategy.
     */
    Optional<ProductRecommendation> findByUserEmailAndStrategy(String userEmail, RecommendationStrategy strategy);

    /**
     * Find all recommendations for a product (all strategies).
     */
    List<ProductRecommendation> findByProductId(String productId);

    /**
     * Find all personalized recommendations for a user.
     */
    List<ProductRecommendation> findByUserEmail(String userEmail);

    /**
     * Clean up expired recommendations.
     */
    void deleteByExpiresAtBefore(LocalDateTime now);

    /**
     * Find recommendations that need refresh (old or expired).
     */
    List<ProductRecommendation> findByGeneratedAtBeforeOrExpiresAtBefore(
            LocalDateTime generatedBefore, LocalDateTime expiredBefore);
}
