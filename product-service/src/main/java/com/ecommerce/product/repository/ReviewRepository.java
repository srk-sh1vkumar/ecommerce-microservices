package com.ecommerce.product.repository;

import com.ecommerce.product.entity.Review;
import com.ecommerce.product.entity.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for managing product reviews.
 */
@Repository
public interface ReviewRepository extends MongoRepository<Review, String> {

    /**
     * Find all approved reviews for a product.
     *
     * @param productId Product ID
     * @param pageable Pagination
     * @return Page of approved reviews
     */
    Page<Review> findByProductIdAndStatus(String productId, ReviewStatus status, Pageable pageable);

    /**
     * Find all reviews by a user for a specific product.
     *
     * @param userEmail User email
     * @param productId Product ID
     * @return Optional review
     */
    Optional<Review> findByUserEmailAndProductId(String userEmail, String productId);

    /**
     * Find all reviews by a user.
     *
     * @param userEmail User email
     * @param pageable Pagination
     * @return Page of reviews
     */
    Page<Review> findByUserEmail(String userEmail, Pageable pageable);

    /**
     * Find all pending reviews for moderation.
     *
     * @param pageable Pagination
     * @return Page of pending reviews
     */
    Page<Review> findByStatus(ReviewStatus status, Pageable pageable);

    /**
     * Count reviews by product and status.
     *
     * @param productId Product ID
     * @param status Review status
     * @return Count of reviews
     */
    long countByProductIdAndStatus(String productId, ReviewStatus status);

    /**
     * Count total reviews for a product.
     *
     * @param productId Product ID
     * @return Total review count
     */
    long countByProductId(String productId);

    /**
     * Calculate average rating for a product (approved reviews only).
     *
     * @param productId Product ID
     * @return Average rating
     */
    @Query("{ 'productId': ?0, 'status': 'APPROVED' }")
    List<Review> findApprovedReviewsByProductId(String productId);

    /**
     * Find verified purchase reviews for a product.
     *
     * @param productId Product ID
     * @param verifiedPurchase Verified purchase flag
     * @param pageable Pagination
     * @return Page of reviews
     */
    Page<Review> findByProductIdAndVerifiedPurchase(String productId, boolean verifiedPurchase, Pageable pageable);

    /**
     * Find reviews by rating for a product.
     *
     * @param productId Product ID
     * @param rating Rating (1-5)
     * @param pageable Pagination
     * @return Page of reviews
     */
    Page<Review> findByProductIdAndRating(String productId, int rating, Pageable pageable);

    /**
     * Delete all reviews for a product (admin only).
     *
     * @param productId Product ID
     */
    void deleteByProductId(String productId);
}
