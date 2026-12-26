package com.ecommerce.product.service;

import com.ecommerce.product.client.MLRecommendationClient;
import com.ecommerce.product.dto.MLRecommendationRequest;
import com.ecommerce.product.dto.MLRecommendationResponse;
import com.ecommerce.product.entity.*;
import com.ecommerce.product.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Product recommendation service with multiple strategies:
 * - Collaborative filtering (user-based and item-based)
 * - Content-based recommendations (similar products)
 * - Frequently bought together
 * - Trending products
 * - Recently viewed
 * - Hybrid personalized recommendations
 */
@Service
public class RecommendationService {

    private static final Logger logger = LoggerFactory.getLogger(RecommendationService.class);

    @Autowired
    private UserBehaviorRepository behaviorRepository;

    @Autowired
    private ProductRecommendationRepository recommendationRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired(required = false)  // Optional - ML service may not be available
    private MLRecommendationClient mlClient;

    @Value("${ml.service.enabled:false}")
    private boolean mlServiceEnabled;

    private static final int DEFAULT_RECOMMENDATION_COUNT = 10;
    private static final int CACHE_DURATION_HOURS = 24;
    private static final int RECENT_BEHAVIOR_DAYS = 30;

    /**
     * Track user behavior for recommendation generation.
     */
    public void trackUserBehavior(String userEmail, String productId, ActionType actionType) {
        try {
            Product product = productRepository.findById(productId).orElse(null);
            if (product == null) {
                logger.warn("Cannot track behavior for non-existent product: {}", productId);
                return;
            }

            UserBehavior behavior = new UserBehavior(userEmail, productId, actionType);
            behavior.setProductName(product.getName());
            behavior.setProductCategory(product.getCategory());

            behaviorRepository.save(behavior);

            logger.debug("Tracked behavior: user={}, product={}, action={}",
                    userEmail, productId, actionType);
        } catch (Exception e) {
            logger.error("Failed to track user behavior: {}", e.getMessage());
        }
    }

    /**
     * Get personalized recommendations for a user (hybrid approach).
     * ECOM-033: Enhanced with ML service (NCF model) with fallback to ECOM-031 algorithms.
     */
    @Cacheable(value = "personalizedRecommendations", key = "#userEmail")
    public List<Product> getPersonalizedRecommendations(String userEmail, int count) {
        logger.info("Generating personalized recommendations for user: {}", userEmail);

        // ECOM-033: Try ML service first (Neural Collaborative Filtering)
        if (mlServiceEnabled && mlClient != null) {
            try {
                logger.debug("Attempting ML-based recommendations for user: {}", userEmail);
                MLRecommendationRequest mlRequest = new MLRecommendationRequest(userEmail, count);
                MLRecommendationResponse mlResponse = mlClient.getNCFRecommendations(mlRequest);

                if (mlResponse != null && mlResponse.getRecommendations() != null) {
                    List<String> productIds = mlResponse.getRecommendations().stream()
                            .map(MLRecommendationResponse.RecommendedItem::getProductId)
                            .collect(Collectors.toList());

                    List<Product> mlProducts = productRepository.findAllById(productIds);

                    if (!mlProducts.isEmpty()) {
                        logger.info("Successfully retrieved {} ML-based recommendations (model: {})",
                                mlProducts.size(), mlResponse.getModelVersion());
                        return mlProducts.subList(0, Math.min(count, mlProducts.size()));
                    }
                }
            } catch (Exception e) {
                logger.warn("ML service unavailable, falling back to ECOM-031 algorithms: {}",
                        e.getMessage());
                // Fall through to ECOM-031 algorithms
            }
        }

        // ECOM-031: Fallback to rule-based hybrid approach
        logger.debug("Using ECOM-031 rule-based recommendations");

        // Check cache first
        Optional<ProductRecommendation> cached = recommendationRepository
                .findByUserEmailAndStrategy(userEmail, RecommendationStrategy.PERSONALIZED);

        if (cached.isPresent() && !isExpired(cached.get())) {
            logger.debug("Using cached personalized recommendations");
            return getProductsFromRecommendation(cached.get(), count);
        }

        // Generate fresh recommendations using hybrid approach
        Map<String, Double> productScores = new HashMap<>();

        // 1. Collaborative filtering (40% weight)
        addCollaborativeFilteringScores(userEmail, productScores, 0.4);

        // 2. Content-based on browsing history (30% weight)
        addContentBasedScores(userEmail, productScores, 0.3);

        // 3. Trending products (20% weight)
        addTrendingScores(productScores, 0.2);

        // 4. Recently viewed boost (10% weight)
        addRecentlyViewedBoost(userEmail, productScores, 0.1);

        // Get top N products
        List<String> topProductIds = productScores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(count)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        // Cache the result
        cacheRecommendation(userEmail, null, RecommendationStrategy.PERSONALIZED,
                topProductIds, productScores);

        return getProductsByIds(topProductIds);
    }

    /**
     * Get frequently bought together products.
     */
    @Cacheable(value = "frequentlyBoughtTogether", key = "#productId")
    public List<Product> getFrequentlyBoughtTogether(String productId, int count) {
        logger.info("Finding frequently bought together for product: {}", productId);

        // Check cache
        Optional<ProductRecommendation> cached = recommendationRepository
                .findByProductIdAndStrategy(productId, RecommendationStrategy.FREQUENTLY_BOUGHT_TOGETHER);

        if (cached.isPresent() && !isExpired(cached.get())) {
            return getProductsFromRecommendation(cached.get(), count);
        }

        // Find products purchased in same sessions
        List<UserBehavior> purchases = behaviorRepository.findPurchasesForProduct(productId);

        Map<String, Integer> coOccurrences = new HashMap<>();

        for (UserBehavior purchase : purchases) {
            if (purchase.getSessionId() != null) {
                // Find other products purchased in same session
                List<UserBehavior> sessionPurchases = behaviorRepository.findAll().stream()
                        .filter(b -> purchase.getSessionId().equals(b.getSessionId()))
                        .filter(b -> !b.getProductId().equals(productId))
                        .filter(b -> b.getActionType() == ActionType.PURCHASE)
                        .collect(Collectors.toList());

                for (UserBehavior other : sessionPurchases) {
                    coOccurrences.merge(other.getProductId(), 1, Integer::sum);
                }
            }
        }

        // Sort by frequency
        List<String> topProductIds = coOccurrences.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(count)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        // Cache result
        Map<String, Double> scores = new HashMap<>();
        coOccurrences.forEach((k, v) -> scores.put(k, v.doubleValue()));
        cacheRecommendation(null, productId, RecommendationStrategy.FREQUENTLY_BOUGHT_TOGETHER,
                topProductIds, scores);

        return getProductsByIds(topProductIds);
    }

    /**
     * Get similar products based on content (category, attributes).
     */
    @Cacheable(value = "similarProducts", key = "#productId")
    public List<Product> getSimilarProducts(String productId, int count) {
        logger.info("Finding similar products for: {}", productId);

        // Check cache
        Optional<ProductRecommendation> cached = recommendationRepository
                .findByProductIdAndStrategy(productId, RecommendationStrategy.SIMILAR_PRODUCTS);

        if (cached.isPresent() && !isExpired(cached.get())) {
            return getProductsFromRecommendation(cached.get(), count);
        }

        Product targetProduct = productRepository.findById(productId).orElse(null);
        if (targetProduct == null) {
            return Collections.emptyList();
        }

        // Find products in same category
        List<Product> candidates = productRepository.findByCategory(targetProduct.getCategory());

        Map<String, Double> similarityScores = new HashMap<>();

        for (Product candidate : candidates) {
            if (!candidate.getId().equals(productId)) {
                double similarity = calculateSimilarity(targetProduct, candidate);
                similarityScores.put(candidate.getId(), similarity);
            }
        }

        List<String> topProductIds = similarityScores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(count)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        // Cache result
        cacheRecommendation(null, productId, RecommendationStrategy.SIMILAR_PRODUCTS,
                topProductIds, similarityScores);

        return getProductsByIds(topProductIds);
    }

    /**
     * Get trending products based on recent activity.
     */
    @Cacheable(value = "trendingProducts")
    public List<Product> getTrendingProducts(int count) {
        logger.info("Finding trending products");

        LocalDateTime since = LocalDateTime.now().minusDays(7);
        List<UserBehavior> recentViews = behaviorRepository.findRecentViews(since);

        Map<String, Long> viewCounts = recentViews.stream()
                .collect(Collectors.groupingBy(UserBehavior::getProductId, Collectors.counting()));

        List<String> topProductIds = viewCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(count)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        return getProductsByIds(topProductIds);
    }

    /**
     * Get user's recently viewed products.
     */
    @Cacheable(value = "recentlyViewed", key = "#userEmail")
    public List<Product> getRecentlyViewed(String userEmail, int count) {
        LocalDateTime since = LocalDateTime.now().minusDays(RECENT_BEHAVIOR_DAYS);

        List<UserBehavior> views = behaviorRepository
                .findByUserEmailAndTimestampAfterOrderByTimestampDesc(userEmail, since)
                .stream()
                .filter(b -> b.getActionType() == ActionType.VIEW)
                .limit(count)
                .collect(Collectors.toList());

        List<String> productIds = views.stream()
                .map(UserBehavior::getProductId)
                .distinct()
                .collect(Collectors.toList());

        return getProductsByIds(productIds);
    }

    // ============= Private Helper Methods =============

    /**
     * Collaborative filtering: Find similar users and recommend what they liked.
     */
    private void addCollaborativeFilteringScores(String userEmail, Map<String, Double> scores, double weight) {
        LocalDateTime since = LocalDateTime.now().minusDays(RECENT_BEHAVIOR_DAYS);
        List<UserBehavior> userBehaviors = behaviorRepository
                .findByUserEmailAndTimestampAfterOrderByTimestampDesc(userEmail, since);

        Set<String> userProducts = userBehaviors.stream()
                .map(UserBehavior::getProductId)
                .collect(Collectors.toSet());

        // Find users who interacted with same products
        Map<String, Integer> similarUsers = new HashMap<>();

        for (String productId : userProducts) {
            List<UserBehavior> otherUsers = behaviorRepository.findByProductId(productId);
            for (UserBehavior behavior : otherUsers) {
                if (!behavior.getUserEmail().equals(userEmail)) {
                    similarUsers.merge(behavior.getUserEmail(), 1, Integer::sum);
                }
            }
        }

        // Recommend products that similar users liked
        for (Map.Entry<String, Integer> entry : similarUsers.entrySet()) {
            String similarUser = entry.getKey();
            List<UserBehavior> theirBehaviors = behaviorRepository
                    .findByUserEmailAndTimestampAfterOrderByTimestampDesc(similarUser, since);

            for (UserBehavior behavior : theirBehaviors) {
                if (!userProducts.contains(behavior.getProductId())) {
                    double score = weight * entry.getValue();
                    scores.merge(behavior.getProductId(), score, Double::sum);
                }
            }
        }
    }

    /**
     * Content-based: Recommend similar products to what user has viewed.
     */
    private void addContentBasedScores(String userEmail, Map<String, Double> scores, double weight) {
        List<Product> recentlyViewed = getRecentlyViewed(userEmail, 5);

        for (Product viewed : recentlyViewed) {
            List<Product> similar = getSimilarProducts(viewed.getId(), 5);
            for (Product product : similar) {
                scores.merge(product.getId(), weight, Double::sum);
            }
        }
    }

    /**
     * Add trending product scores.
     */
    private void addTrendingScores(Map<String, Double> scores, double weight) {
        List<Product> trending = getTrendingProducts(10);
        for (int i = 0; i < trending.size(); i++) {
            double score = weight * (10 - i) / 10.0; // Decay score
            scores.merge(trending.get(i).getId(), score, Double::sum);
        }
    }

    /**
     * Boost recently viewed products.
     */
    private void addRecentlyViewedBoost(String userEmail, Map<String, Double> scores, double weight) {
        List<Product> recentlyViewed = getRecentlyViewed(userEmail, 5);
        for (Product product : recentlyViewed) {
            scores.merge(product.getId(), weight, Double::sum);
        }
    }

    /**
     * Calculate content similarity between two products.
     */
    private double calculateSimilarity(Product p1, Product p2) {
        double score = 0.0;

        // Same category: +0.5
        if (p1.getCategory().equals(p2.getCategory())) {
            score += 0.5;
        }

        // Similar price range: +0.3
        double priceDiff = Math.abs(p1.getPrice().doubleValue() - p2.getPrice().doubleValue());
        double avgPrice = (p1.getPrice().doubleValue() + p2.getPrice().doubleValue()) / 2;
        if (priceDiff / avgPrice < 0.2) {
            score += 0.3;
        }

        // Similar rating: +0.2
        if (p1.getAverageRating() != null && p2.getAverageRating() != null) {
            double ratingDiff = Math.abs(p1.getAverageRating() - p2.getAverageRating());
            if (ratingDiff < 0.5) {
                score += 0.2;
            }
        }

        return score;
    }

    /**
     * Cache recommendation result.
     */
    @Async
    protected void cacheRecommendation(String userEmail, String productId,
                                      RecommendationStrategy strategy,
                                      List<String> productIds,
                                      Map<String, Double> scores) {
        try {
            ProductRecommendation recommendation = new ProductRecommendation(userEmail, productId, strategy);
            recommendation.setExpiresAt(LocalDateTime.now().plusHours(CACHE_DURATION_HOURS));

            List<ProductRecommendation.RecommendedItem> items = new ArrayList<>();
            for (String pid : productIds) {
                Double score = scores.getOrDefault(pid, 0.0);
                items.add(new ProductRecommendation.RecommendedItem(pid, score, strategy.toString()));
            }
            recommendation.setRecommendedItems(items);

            recommendationRepository.save(recommendation);
            logger.debug("Cached recommendation: strategy={}, items={}", strategy, items.size());
        } catch (Exception e) {
            logger.error("Failed to cache recommendation: {}", e.getMessage());
        }
    }

    /**
     * Check if recommendation is expired.
     */
    private boolean isExpired(ProductRecommendation recommendation) {
        return recommendation.getExpiresAt() != null &&
               recommendation.getExpiresAt().isBefore(LocalDateTime.now());
    }

    /**
     * Get products from cached recommendation.
     */
    private List<Product> getProductsFromRecommendation(ProductRecommendation recommendation, int count) {
        List<String> productIds = recommendation.getRecommendedItems().stream()
                .limit(count)
                .map(ProductRecommendation.RecommendedItem::getProductId)
                .collect(Collectors.toList());

        return getProductsByIds(productIds);
    }

    /**
     * Get products by IDs, preserving order.
     */
    private List<Product> getProductsByIds(List<String> productIds) {
        Map<String, Product> productMap = new HashMap<>();
        for (String id : productIds) {
            productRepository.findById(id).ifPresent(p -> productMap.put(id, p));
        }

        // Preserve order
        return productIds.stream()
                .filter(productMap::containsKey)
                .map(productMap::get)
                .collect(Collectors.toList());
    }

    /**
     * Cleanup expired recommendations (scheduled task).
     */
    public void cleanupExpiredRecommendations() {
        try {
            recommendationRepository.deleteByExpiresAtBefore(LocalDateTime.now());
            logger.info("Cleaned up expired recommendations");
        } catch (Exception e) {
            logger.error("Failed to cleanup expired recommendations: {}", e.getMessage());
        }
    }

    /**
     * Cleanup old behavior data (scheduled task).
     */
    public void cleanupOldBehaviors() {
        try {
            LocalDateTime cutoff = LocalDateTime.now().minusDays(90); // Keep 90 days
            behaviorRepository.deleteByTimestampBefore(cutoff);
            logger.info("Cleaned up old user behaviors");
        } catch (Exception e) {
            logger.error("Failed to cleanup old behaviors: {}", e.getMessage());
        }
    }
}
