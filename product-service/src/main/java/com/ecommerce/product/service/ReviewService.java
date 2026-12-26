package com.ecommerce.product.service;

import com.ecommerce.product.entity.Product;
import com.ecommerce.product.entity.Review;
import com.ecommerce.product.entity.ReviewStatus;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.repository.ReviewRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Service for managing product reviews with verified purchase validation,
 * rating aggregation, and moderation.
 */
@Service
public class ReviewService {

    private static final Logger logger = LoggerFactory.getLogger(ReviewService.class);

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired(required = false)
    private OrderServiceClient orderServiceClient;

    /**
     * Feign client for order-service to verify purchases.
     */
    @FeignClient(name = "order-service", fallback = OrderServiceClientFallback.class)
    interface OrderServiceClient {
        @GetMapping("/api/orders/verify-purchase")
        boolean verifyPurchase(@RequestParam String userEmail, @RequestParam String productId);
    }

    /**
     * Fallback for order service client.
     */
    @Service
    static class OrderServiceClientFallback implements OrderServiceClient {
        private static final Logger logger = LoggerFactory.getLogger(OrderServiceClientFallback.class);

        @Override
        public boolean verifyPurchase(String userEmail, String productId) {
            logger.warn("Order service unavailable - cannot verify purchase for user: {}, product: {}",
                    userEmail, productId);
            return false; // Assume not verified if service is down
        }
    }

    /**
     * Create a new review with verified purchase check.
     *
     * @param review Review to create
     * @return Created review
     */
    public Review createReview(Review review) {
        logger.info("Creating review for product: {} by user: {}", review.getProductId(), review.getUserEmail());

        // Validate product exists
        Product product = productRepository.findById(review.getProductId())
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + review.getProductId()));

        // Check if user already reviewed this product
        Optional<Review> existingReview = reviewRepository.findByUserEmailAndProductId(
                review.getUserEmail(), review.getProductId());

        if (existingReview.isPresent()) {
            throw new IllegalStateException("User has already reviewed this product");
        }

        // Validate rating
        if (review.getRating() < 1 || review.getRating() > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }

        // Verify purchase
        boolean isPurchaseVerified = verifyPurchase(review.getUserEmail(), review.getProductId());
        review.setVerifiedPurchase(isPurchaseVerified);

        // Set initial status (auto-approve verified purchases, otherwise pending moderation)
        if (isPurchaseVerified) {
            review.setStatus(ReviewStatus.APPROVED);
            logger.info("Auto-approved review from verified purchase");
        } else {
            review.setStatus(ReviewStatus.PENDING);
            logger.info("Review set to pending moderation (not a verified purchase)");
        }

        // Save review
        Review savedReview = reviewRepository.save(review);

        // Update product rating aggregation
        updateProductRating(review.getProductId());

        logger.info("Review created successfully: {}", savedReview.getId());
        return savedReview;
    }

    /**
     * Verify if user has purchased the product.
     *
     * @param userEmail User email
     * @param productId Product ID
     * @return true if purchase is verified
     */
    public boolean verifyPurchase(String userEmail, String productId) {
        if (orderServiceClient == null) {
            logger.warn("Order service client not available - skipping purchase verification");
            return false;
        }

        try {
            return orderServiceClient.verifyPurchase(userEmail, productId);
        } catch (Exception e) {
            logger.error("Failed to verify purchase for user: {}, product: {}", userEmail, productId, e);
            return false;
        }
    }

    /**
     * Get approved reviews for a product.
     *
     * @param productId Product ID
     * @param pageable Pagination
     * @return Page of approved reviews
     */
    public Page<Review> getProductReviews(String productId, Pageable pageable) {
        return reviewRepository.findByProductIdAndStatus(productId, ReviewStatus.APPROVED, pageable);
    }

    /**
     * Get reviews by user.
     *
     * @param userEmail User email
     * @param pageable Pagination
     * @return Page of reviews
     */
    public Page<Review> getUserReviews(String userEmail, Pageable pageable) {
        return reviewRepository.findByUserEmail(userEmail, pageable);
    }

    /**
     * Get pending reviews for moderation.
     *
     * @param pageable Pagination
     * @return Page of pending reviews
     */
    public Page<Review> getPendingReviews(Pageable pageable) {
        return reviewRepository.findByStatus(ReviewStatus.PENDING, pageable);
    }

    /**
     * Approve a review.
     *
     * @param reviewId Review ID
     * @param moderatorEmail Moderator email
     * @return Approved review
     */
    public Review approveReview(String reviewId, String moderatorEmail) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review not found: " + reviewId));

        review.approve(moderatorEmail);
        Review approvedReview = reviewRepository.save(review);

        // Update product rating
        updateProductRating(review.getProductId());

        logger.info("Review approved: {} by moderator: {}", reviewId, moderatorEmail);
        return approvedReview;
    }

    /**
     * Reject a review.
     *
     * @param reviewId Review ID
     * @param moderatorEmail Moderator email
     * @param notes Rejection notes
     * @return Rejected review
     */
    public Review rejectReview(String reviewId, String moderatorEmail, String notes) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review not found: " + reviewId));

        review.reject(moderatorEmail, notes);
        Review rejectedReview = reviewRepository.save(review);

        logger.info("Review rejected: {} by moderator: {}", reviewId, moderatorEmail);
        return rejectedReview;
    }

    /**
     * Mark review as helpful.
     *
     * @param reviewId Review ID
     * @return Updated review
     */
    public Review markHelpful(String reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review not found: " + reviewId));

        review.markHelpful();
        return reviewRepository.save(review);
    }

    /**
     * Mark review as not helpful.
     *
     * @param reviewId Review ID
     * @return Updated review
     */
    public Review markNotHelpful(String reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review not found: " + reviewId));

        review.markNotHelpful();
        return reviewRepository.save(review);
    }

    /**
     * Update product's average rating and review count.
     *
     * @param productId Product ID
     */
    public void updateProductRating(String productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        // Get all approved reviews
        List<Review> approvedReviews = reviewRepository.findApprovedReviewsByProductId(productId);

        if (approvedReviews.isEmpty()) {
            product.setAverageRating(0.0);
            product.setReviewCount(0);
        } else {
            // Calculate average rating
            double avgRating = approvedReviews.stream()
                    .mapToInt(Review::getRating)
                    .average()
                    .orElse(0.0);

            // Round to 1 decimal place
            BigDecimal roundedRating = BigDecimal.valueOf(avgRating)
                    .setScale(1, RoundingMode.HALF_UP);

            product.setAverageRating(roundedRating.doubleValue());
            product.setReviewCount(approvedReviews.size());
        }

        productRepository.save(product);
        logger.info("Updated product rating: {} - avg: {}, count: {}",
                productId, product.getAverageRating(), product.getReviewCount());
    }

    /**
     * Get rating breakdown for a product.
     *
     * @param productId Product ID
     * @return Map of rating (1-5) to count
     */
    public Map<Integer, Long> getRatingBreakdown(String productId) {
        List<Review> reviews = reviewRepository.findApprovedReviewsByProductId(productId);

        Map<Integer, Long> breakdown = new HashMap<>();
        for (int i = 1; i <= 5; i++) {
            breakdown.put(i, 0L);
        }

        reviews.forEach(review ->
                breakdown.merge(review.getRating(), 1L, Long::sum)
        );

        return breakdown;
    }

    /**
     * Get review statistics for a product.
     *
     * @param productId Product ID
     * @return Review statistics
     */
    public Map<String, Object> getReviewStatistics(String productId) {
        List<Review> reviews = reviewRepository.findApprovedReviewsByProductId(productId);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalReviews", reviews.size());

        if (reviews.isEmpty()) {
            stats.put("averageRating", 0.0);
            stats.put("ratingBreakdown", getRatingBreakdown(productId));
            stats.put("verifiedPurchaseCount", 0L);
            return stats;
        }

        // Calculate average
        double avgRating = reviews.stream()
                .mapToInt(Review::getRating)
                .average()
                .orElse(0.0);

        stats.put("averageRating", BigDecimal.valueOf(avgRating).setScale(1, RoundingMode.HALF_UP).doubleValue());
        stats.put("ratingBreakdown", getRatingBreakdown(productId));

        // Verified purchase count
        long verifiedCount = reviews.stream()
                .filter(Review::isVerifiedPurchase)
                .count();
        stats.put("verifiedPurchaseCount", verifiedCount);

        return stats;
    }

    /**
     * Delete a review (admin only).
     *
     * @param reviewId Review ID
     */
    public void deleteReview(String reviewId) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Review not found: " + reviewId));

        String productId = review.getProductId();
        reviewRepository.deleteById(reviewId);

        // Update product rating
        updateProductRating(productId);

        logger.info("Review deleted: {}", reviewId);
    }
}
