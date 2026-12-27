package com.ecommerce.product.controller;

import com.ecommerce.product.dto.ProductSearchRequest;
import com.ecommerce.product.dto.ProductSearchResponse;
import com.ecommerce.product.service.ProductIndexingService;
import com.ecommerce.product.service.ProductSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * REST controller for advanced product search operations.
 *
 * Provides endpoints for:
 * - Full-text search
 * - Filtered search
 * - Faceted search
 * - Search suggestions/autocomplete
 * - Index management
 */
@RestController
@RequestMapping("/api/products/search")
@Tag(name = "Product Search", description = "Advanced product search and filtering APIs")
public class ProductSearchController {

    private static final Logger logger = LoggerFactory.getLogger(ProductSearchController.class);

    private final ProductSearchService searchService;
    private final ProductIndexingService indexingService;

    public ProductSearchController(ProductSearchService searchService,
                                    ProductIndexingService indexingService) {
        this.searchService = searchService;
        this.indexingService = indexingService;
    }

    /**
     * Advanced product search with filtering and sorting.
     *
     * @param request Search parameters
     * @return Search results with pagination
     */
    @PostMapping
    @Operation(summary = "Advanced product search",
               description = "Search products with full-text search, filters, and sorting")
    public ResponseEntity<ProductSearchResponse> search(@RequestBody ProductSearchRequest request) {
        logger.info("Received search request: keyword={}", request.getKeyword());

        try {
            ProductSearchResponse response = searchService.search(request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Search failed", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Quick search by keyword only.
     *
     * @param keyword Search keyword
     * @param page Page number (default: 0)
     * @param size Page size (default: 20)
     * @return Search results
     */
    @GetMapping(params = "keyword")
    @Operation(summary = "Quick keyword search",
               description = "Simple keyword search on product name and description")
    public ResponseEntity<ProductSearchResponse> quickSearch(
            @RequestParam @Parameter(description = "Search keyword") String keyword,
            @RequestParam(defaultValue = "0") @Parameter(description = "Page number") int page,
            @RequestParam(defaultValue = "20") @Parameter(description = "Page size") int size) {

        logger.info("Quick search: keyword={}, page={}, size={}", keyword, page, size);

        try {
            ProductSearchResponse response = searchService.quickSearch(keyword, page, size);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Quick search failed", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Search products by category.
     *
     * @param category Category name
     * @param page Page number (default: 0)
     * @param size Page size (default: 20)
     * @return Products in category
     */
    @GetMapping("/category/{category}")
    @Operation(summary = "Search by category",
               description = "Get all products in a specific category")
    public ResponseEntity<ProductSearchResponse> searchByCategory(
            @PathVariable @Parameter(description = "Category name") String category,
            @RequestParam(defaultValue = "0") @Parameter(description = "Page number") int page,
            @RequestParam(defaultValue = "20") @Parameter(description = "Page size") int size) {

        logger.info("Category search: category={}, page={}, size={}", category, page, size);

        try {
            ProductSearchResponse response = searchService.searchByCategory(category, page, size);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Category search failed", e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Reindex all products from MongoDB to Elasticsearch.
     *
     * @return Indexing result
     */
    @PostMapping("/reindex")
    @Operation(summary = "Reindex all products",
               description = "Rebuild the Elasticsearch index from MongoDB data")
    public ResponseEntity<Map<String, Object>> reindex() {
        logger.info("Reindex request received");

        try {
            long count = indexingService.reindexInBatches(100);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("productsIndexed", count);
            response.put("message", "Successfully reindexed " + count + " products");

            logger.info("Reindex completed: {} products", count);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Reindex failed", e);

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }

    /**
     * Get index statistics.
     *
     * @return Index stats
     */
    @GetMapping("/stats")
    @Operation(summary = "Get search index statistics",
               description = "Get information about the Elasticsearch index")
    public ResponseEntity<Map<String, Object>> getIndexStats() {
        logger.info("Index stats request received");

        try {
            Map<String, Object> stats = new HashMap<>();
            stats.put("indexedProductCount", indexingService.getIndexedCount());
            stats.put("indexName", "products");
            stats.put("status", "available");

            return ResponseEntity.ok(stats);
        } catch (Exception e) {
            logger.error("Failed to fetch index stats", e);

            Map<String, Object> stats = new HashMap<>();
            stats.put("status", "error");
            stats.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(stats);
        }
    }

    /**
     * Get search suggestions/autocomplete.
     *
     * @param query Search query prefix
     * @param limit Maximum number of suggestions (default: 5)
     * @return List of suggested product names
     */
    @GetMapping("/suggest")
    @Operation(summary = "Get search suggestions",
               description = "Get autocomplete suggestions for product search")
    public ResponseEntity<Map<String, Object>> getSuggestions(
            @RequestParam @Parameter(description = "Search prefix") String query,
            @RequestParam(defaultValue = "5") @Parameter(description = "Max suggestions") int limit) {

        logger.info("Suggestions request: query={}, limit={}", query, limit);

        try {
            List<String> suggestions = searchService.getSuggestions(query, limit);

            Map<String, Object> response = new HashMap<>();
            response.put("query", query);
            response.put("suggestions", suggestions);
            response.put("count", suggestions.size());

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Failed to get suggestions", e);

            Map<String, Object> response = new HashMap<>();
            response.put("query", query);
            response.put("suggestions", List.of());
            response.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }
}
