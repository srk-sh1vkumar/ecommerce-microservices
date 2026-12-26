package com.ecommerce.product.controller;

import com.ecommerce.product.dto.ReviewRequest;
import com.ecommerce.product.entity.Review;
import com.ecommerce.product.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST API controller for product reviews.
 * Provides endpoints for creating, viewing, and moderating reviews.
 */
@RestController
@RequestMapping("/api/reviews")
@Tag(name = "Product Reviews", description = "Product review and rating management APIs")
public class ReviewController {

    private static final Logger logger = LoggerFactory.getLogger(ReviewController.class);

    @Autowired
    private ReviewService reviewService;

    /**
     * Create a new product review.
     *
     * @param request Review request
     * @return Created review
     */
    @PostMapping
    @Operation(summary = "Create review", description = "Submit a new product review with automatic verified purchase check")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Review created successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request or user already reviewed this product"),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    public ResponseEntity<?> createReview(@Valid @RequestBody ReviewRequest request) {
        logger.info("POST /api/reviews - Creating review for product: {}", request.getProductId());

        try {
            Review review = new Review(
                    request.getProductId(),
                    request.getUserEmail(),
                    request.getUserName(),
                    request.getRating(),
                    request.getTitle(),
                    request.getComment()
            );

            Review createdReview = reviewService.createReview(review);
            return ResponseEntity.status(HttpStatus.CREATED).body(createdReview);

        } catch (IllegalArgumentException e) {
            logger.error("Invalid request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(e.getMessage());
        } catch (IllegalStateException e) {
            logger.error("User already reviewed product: {}", e.getMessage());
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Get reviews for a product.
     *
     * @param productId Product ID
     * @param page Page number (default: 0)
     * @param size Page size (default: 10)
     * @param sort Sort field (default: createdAt)
     * @return Page of approved reviews
     */
    @GetMapping("/product/{productId}")
    @Operation(summary = "Get product reviews", description = "Retrieve all approved reviews for a product")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved reviews")
    })
    public ResponseEntity<Page<Review>> getProductReviews(
            @Parameter(description = "Product ID", required = true)
            @PathVariable String productId,
            @Parameter(description = "Page number (0-indexed)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "Sort field")
            @RequestParam(defaultValue = "createdAt") String sort) {

        logger.info("GET /api/reviews/product/{} - page: {}, size: {}", productId, page, size);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, sort));
        Page<Review> reviews = reviewService.getProductReviews(productId, pageable);

        return ResponseEntity.ok(reviews);
    }

    /**
     * Get review statistics for a product.
     *
     * @param productId Product ID
     * @return Review statistics
     */
    @GetMapping("/product/{productId}/stats")
    @Operation(summary = "Get review statistics", description = "Get aggregated review statistics including rating breakdown")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved statistics")
    })
    public ResponseEntity<Map<String, Object>> getReviewStatistics(
            @Parameter(description = "Product ID", required = true)
            @PathVariable String productId) {

        logger.info("GET /api/reviews/product/{}/stats", productId);

        Map<String, Object> stats = reviewService.getReviewStatistics(productId);
        return ResponseEntity.ok(stats);
    }

    /**
     * Get reviews by user.
     *
     * @param userEmail User email
     * @param page Page number
     * @param size Page size
     * @return Page of user's reviews
     */
    @GetMapping("/user/{userEmail}")
    @Operation(summary = "Get user reviews", description = "Retrieve all reviews submitted by a user")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved reviews")
    })
    public ResponseEntity<Page<Review>> getUserReviews(
            @Parameter(description = "User email", required = true)
            @PathVariable String userEmail,
            @Parameter(description = "Page number (0-indexed)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "10") int size) {

        logger.info("GET /api/reviews/user/{} - page: {}, size: {}", userEmail, page, size);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Review> reviews = reviewService.getUserReviews(userEmail, pageable);

        return ResponseEntity.ok(reviews);
    }

    /**
     * Get pending reviews for moderation (admin only).
     *
     * @param page Page number
     * @param size Page size
     * @return Page of pending reviews
     */
    @GetMapping("/pending")
    @Operation(summary = "Get pending reviews", description = "Retrieve all reviews pending moderation (admin only)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Successfully retrieved pending reviews")
    })
    public ResponseEntity<Page<Review>> getPendingReviews(
            @Parameter(description = "Page number (0-indexed)")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "20") int size) {

        logger.info("GET /api/reviews/pending - page: {}, size: {}", page, size);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt"));
        Page<Review> reviews = reviewService.getPendingReviews(pageable);

        return ResponseEntity.ok(reviews);
    }

    /**
     * Approve a review (admin only).
     *
     * @param reviewId Review ID
     * @param moderatorEmail Moderator email
     * @return Approved review
     */
    @PostMapping("/{reviewId}/approve")
    @Operation(summary = "Approve review", description = "Approve a pending review (admin only)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Review approved successfully"),
            @ApiResponse(responseCode = "404", description = "Review not found")
    })
    public ResponseEntity<?> approveReview(
            @Parameter(description = "Review ID", required = true)
            @PathVariable String reviewId,
            @Parameter(description = "Moderator email", required = true)
            @RequestParam String moderatorEmail) {

        logger.info("POST /api/reviews/{}/approve - moderator: {}", reviewId, moderatorEmail);

        try {
            Review review = reviewService.approveReview(reviewId, moderatorEmail);
            return ResponseEntity.ok(review);
        } catch (IllegalArgumentException e) {
            logger.error("Review not found: {}", reviewId);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Reject a review (admin only).
     *
     * @param reviewId Review ID
     * @param moderatorEmail Moderator email
     * @param notes Rejection notes
     * @return Rejected review
     */
    @PostMapping("/{reviewId}/reject")
    @Operation(summary = "Reject review", description = "Reject a pending review (admin only)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Review rejected successfully"),
            @ApiResponse(responseCode = "404", description = "Review not found")
    })
    public ResponseEntity<?> rejectReview(
            @Parameter(description = "Review ID", required = true)
            @PathVariable String reviewId,
            @Parameter(description = "Moderator email", required = true)
            @RequestParam String moderatorEmail,
            @Parameter(description = "Rejection notes")
            @RequestParam(required = false) String notes) {

        logger.info("POST /api/reviews/{}/reject - moderator: {}", reviewId, moderatorEmail);

        try {
            Review review = reviewService.rejectReview(reviewId, moderatorEmail, notes);
            return ResponseEntity.ok(review);
        } catch (IllegalArgumentException e) {
            logger.error("Review not found: {}", reviewId);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Mark review as helpful.
     *
     * @param reviewId Review ID
     * @return Updated review
     */
    @PostMapping("/{reviewId}/helpful")
    @Operation(summary = "Mark review as helpful", description = "Increment helpful count for a review")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Review marked as helpful"),
            @ApiResponse(responseCode = "404", description = "Review not found")
    })
    public ResponseEntity<?> markHelpful(
            @Parameter(description = "Review ID", required = true)
            @PathVariable String reviewId) {

        logger.info("POST /api/reviews/{}/helpful", reviewId);

        try {
            Review review = reviewService.markHelpful(reviewId);
            return ResponseEntity.ok(review);
        } catch (IllegalArgumentException e) {
            logger.error("Review not found: {}", reviewId);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Mark review as not helpful.
     *
     * @param reviewId Review ID
     * @return Updated review
     */
    @PostMapping("/{reviewId}/not-helpful")
    @Operation(summary = "Mark review as not helpful", description = "Increment not helpful count for a review")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Review marked as not helpful"),
            @ApiResponse(responseCode = "404", description = "Review not found")
    })
    public ResponseEntity<?> markNotHelpful(
            @Parameter(description = "Review ID", required = true)
            @PathVariable String reviewId) {

        logger.info("POST /api/reviews/{}/not-helpful", reviewId);

        try {
            Review review = reviewService.markNotHelpful(reviewId);
            return ResponseEntity.ok(review);
        } catch (IllegalArgumentException e) {
            logger.error("Review not found: {}", reviewId);
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Delete a review (admin only).
     *
     * @param reviewId Review ID
     * @return Success message
     */
    @DeleteMapping("/{reviewId}")
    @Operation(summary = "Delete review", description = "Delete a review (admin only)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Review deleted successfully"),
            @ApiResponse(responseCode = "404", description = "Review not found")
    })
    public ResponseEntity<?> deleteReview(
            @Parameter(description = "Review ID", required = true)
            @PathVariable String reviewId) {

        logger.info("DELETE /api/reviews/{}", reviewId);

        try {
            reviewService.deleteReview(reviewId);
            return ResponseEntity.ok("Review deleted successfully");
        } catch (IllegalArgumentException e) {
            logger.error("Review not found: {}", reviewId);
            return ResponseEntity.notFound().build();
        }
    }
}
