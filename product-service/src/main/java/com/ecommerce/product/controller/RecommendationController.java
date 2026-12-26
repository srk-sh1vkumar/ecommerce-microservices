package com.ecommerce.product.controller;

import com.ecommerce.product.entity.ActionType;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.service.RecommendationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST API for product recommendations.
 * Provides multiple recommendation strategies including personalized,
 * frequently bought together, similar products, and trending.
 */
@RestController
@RequestMapping("/api/recommendations")
@Tag(name = "Product Recommendations", description = "ML-powered product recommendation APIs with multiple strategies")
public class RecommendationController {

    private static final Logger logger = LoggerFactory.getLogger(RecommendationController.class);

    @Autowired
    private RecommendationService recommendationService;

    @Operation(
            summary = "Get Personalized Recommendations",
            description = "Returns personalized product recommendations using hybrid ML approach (collaborative filtering + content-based + trending)"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Recommendations generated successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = Product.class)))),
            @ApiResponse(responseCode = "400", description = "Invalid parameters")
    })
    @GetMapping("/personalized")
    public ResponseEntity<List<Product>> getPersonalizedRecommendations(
            @Parameter(description = "User email for personalization", required = true, example = "user@example.com")
            @RequestParam String userEmail,
            @Parameter(description = "Number of recommendations to return", example = "10")
            @RequestParam(defaultValue = "10") int count) {

        logger.info("GET /api/recommendations/personalized - user: {}, count: {}", userEmail, count);

        try {
            List<Product> recommendations = recommendationService.getPersonalizedRecommendations(userEmail, count);
            return ResponseEntity.ok(recommendations);
        } catch (Exception e) {
            logger.error("Failed to get personalized recommendations: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    @Operation(
            summary = "Get Frequently Bought Together",
            description = "Returns products frequently purchased together with the specified product"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Recommendations found",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = Product.class)))),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    @GetMapping("/frequently-bought-together/{productId}")
    public ResponseEntity<List<Product>> getFrequentlyBoughtTogether(
            @Parameter(description = "Product ID", required = true, example = "507f1f77bcf86cd799439011")
            @PathVariable String productId,
            @Parameter(description = "Number of recommendations", example = "5")
            @RequestParam(defaultValue = "5") int count) {

        logger.info("GET /api/recommendations/frequently-bought-together/{} - count: {}", productId, count);

        try {
            List<Product> recommendations = recommendationService.getFrequentlyBoughtTogether(productId, count);
            return ResponseEntity.ok(recommendations);
        } catch (Exception e) {
            logger.error("Failed to get frequently bought together: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    @Operation(
            summary = "Get Similar Products",
            description = "Returns products similar to the specified product based on category, price, and attributes"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Similar products found",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = Product.class)))),
            @ApiResponse(responseCode = "404", description = "Product not found")
    })
    @GetMapping("/similar/{productId}")
    public ResponseEntity<List<Product>> getSimilarProducts(
            @Parameter(description = "Product ID", required = true, example = "507f1f77bcf86cd799439011")
            @PathVariable String productId,
            @Parameter(description = "Number of similar products", example = "10")
            @RequestParam(defaultValue = "10") int count) {

        logger.info("GET /api/recommendations/similar/{} - count: {}", productId, count);

        try {
            List<Product> recommendations = recommendationService.getSimilarProducts(productId, count);
            return ResponseEntity.ok(recommendations);
        } catch (Exception e) {
            logger.error("Failed to get similar products: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    @Operation(
            summary = "Get Trending Products",
            description = "Returns currently trending products based on recent user activity"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Trending products retrieved",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = Product.class))))
    })
    @GetMapping("/trending")
    public ResponseEntity<List<Product>> getTrendingProducts(
            @Parameter(description = "Number of trending products", example = "10")
            @RequestParam(defaultValue = "10") int count) {

        logger.info("GET /api/recommendations/trending - count: {}", count);

        try {
            List<Product> trending = recommendationService.getTrendingProducts(count);
            return ResponseEntity.ok(trending);
        } catch (Exception e) {
            logger.error("Failed to get trending products: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    @Operation(
            summary = "Get Recently Viewed Products",
            description = "Returns user's recently viewed products"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Recently viewed products retrieved",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = Product.class))))
    })
    @GetMapping("/recently-viewed")
    public ResponseEntity<List<Product>> getRecentlyViewed(
            @Parameter(description = "User email", required = true, example = "user@example.com")
            @RequestParam String userEmail,
            @Parameter(description = "Number of products", example = "10")
            @RequestParam(defaultValue = "10") int count) {

        logger.info("GET /api/recommendations/recently-viewed - user: {}, count: {}", userEmail, count);

        try {
            List<Product> recentlyViewed = recommendationService.getRecentlyViewed(userEmail, count);
            return ResponseEntity.ok(recentlyViewed);
        } catch (Exception e) {
            logger.error("Failed to get recently viewed: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }

    @Operation(
            summary = "Track User Behavior",
            description = "Track user interaction with products for recommendation generation. This endpoint is called automatically by frontend when users view/add/purchase products."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Behavior tracked successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request")
    })
    @PostMapping("/track")
    public ResponseEntity<Map<String, String>> trackBehavior(
            @Parameter(description = "User email", required = true)
            @RequestParam String userEmail,
            @Parameter(description = "Product ID", required = true)
            @RequestParam String productId,
            @Parameter(description = "Action type (VIEW, ADD_TO_CART, PURCHASE, WISHLIST, SEARCH, CLICK)", required = true)
            @RequestParam ActionType actionType) {

        logger.info("POST /api/recommendations/track - user: {}, product: {}, action: {}",
                userEmail, productId, actionType);

        try {
            recommendationService.trackUserBehavior(userEmail, productId, actionType);
            return ResponseEntity.ok(Map.of(
                    "status", "success",
                    "message", "Behavior tracked successfully"
            ));
        } catch (Exception e) {
            logger.error("Failed to track behavior: {}", e.getMessage());
            return ResponseEntity.badRequest()
                    .body(Map.of("status", "error", "message", e.getMessage()));
        }
    }

    @Operation(
            summary = "Get Recommendation Summary",
            description = "Returns a summary of available recommendation types for a user and product"
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Summary retrieved successfully")
    })
    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getRecommendationSummary(
            @Parameter(description = "User email", required = true)
            @RequestParam String userEmail,
            @Parameter(description = "Product ID (optional)")
            @RequestParam(required = false) String productId) {

        logger.info("GET /api/recommendations/summary - user: {}, product: {}", userEmail, productId);

        try {
            Map<String, Object> summary = Map.of(
                    "personalized", recommendationService.getPersonalizedRecommendations(userEmail, 5).size() > 0,
                    "recentlyViewed", recommendationService.getRecentlyViewed(userEmail, 5).size() > 0,
                    "trending", true,
                    "frequentlyBoughtTogether", productId != null &&
                            recommendationService.getFrequentlyBoughtTogether(productId, 5).size() > 0,
                    "similarProducts", productId != null &&
                            recommendationService.getSimilarProducts(productId, 5).size() > 0
            );

            return ResponseEntity.ok(summary);
        } catch (Exception e) {
            logger.error("Failed to get recommendation summary: {}", e.getMessage());
            return ResponseEntity.badRequest().build();
        }
    }
}
