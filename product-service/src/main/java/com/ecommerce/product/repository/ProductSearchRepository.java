package com.ecommerce.product.repository;

import com.ecommerce.product.entity.ProductSearchDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.elasticsearch.annotations.Query;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * Elasticsearch repository for advanced product search operations.
 *
 * Provides full-text search, filtering, and faceted search capabilities
 * using Spring Data Elasticsearch.
 */
@Repository
public interface ProductSearchRepository extends ElasticsearchRepository<ProductSearchDocument, String> {

    /**
     * Full-text search on product name and description with pagination.
     *
     * @param name Name to search for
     * @param description Description to search for
     * @param pageable Pagination information
     * @return Page of matching products
     */
    Page<ProductSearchDocument> findByNameContainingOrDescriptionContaining(
            String name, String description, Pageable pageable);

    /**
     * Search by category with pagination.
     *
     * @param category Category to filter by
     * @param pageable Pagination information
     * @return Page of products in the category
     */
    Page<ProductSearchDocument> findByCategory(String category, Pageable pageable);

    /**
     * Search by brand with pagination.
     *
     * @param brand Brand to filter by
     * @param pageable Pagination information
     * @return Page of products from the brand
     */
    Page<ProductSearchDocument> findByBrand(String brand, Pageable pageable);

    /**
     * Filter products by price range.
     *
     * @param minPrice Minimum price (inclusive)
     * @param maxPrice Maximum price (inclusive)
     * @param pageable Pagination information
     * @return Page of products within price range
     */
    Page<ProductSearchDocument> findByPriceBetween(
            BigDecimal minPrice, BigDecimal maxPrice, Pageable pageable);

    /**
     * Filter products in stock only.
     *
     * @param inStock In stock status
     * @param pageable Pagination information
     * @return Page of in-stock products
     */
    Page<ProductSearchDocument> findByInStock(Boolean inStock, Pageable pageable);

    /**
     * Find products by multiple categories.
     *
     * @param categories List of categories
     * @param pageable Pagination information
     * @return Page of products in any of the specified categories
     */
    Page<ProductSearchDocument> findByCategoryIn(List<String> categories, Pageable pageable);

    /**
     * Find products by multiple brands.
     *
     * @param brands List of brands
     * @param pageable Pagination information
     * @return Page of products from any of the specified brands
     */
    Page<ProductSearchDocument> findByBrandIn(List<String> brands, Pageable pageable);

    /**
     * Advanced search with full-text search and category filter.
     *
     * @param name Name to search for
     * @param description Description to search for
     * @param category Category to filter by
     * @param pageable Pagination information
     * @return Page of matching products
     */
    Page<ProductSearchDocument> findByNameContainingOrDescriptionContainingAndCategory(
            String name, String description, String category, Pageable pageable);

    /**
     * Search with price range and category filter.
     *
     * @param category Category to filter by
     * @param minPrice Minimum price
     * @param maxPrice Maximum price
     * @param pageable Pagination information
     * @return Page of matching products
     */
    Page<ProductSearchDocument> findByCategoryAndPriceBetween(
            String category, BigDecimal minPrice, BigDecimal maxPrice, Pageable pageable);

    /**
     * Find products by minimum rating.
     *
     * @param minRating Minimum rating threshold
     * @param pageable Pagination information
     * @return Page of highly-rated products
     */
    Page<ProductSearchDocument> findByRatingGreaterThanEqual(Double minRating, Pageable pageable);

    /**
     * Get distinct categories for faceted search.
     *
     * @return List of unique categories
     */
    @Query("{\"aggs\": {\"categories\": {\"terms\": {\"field\": \"category\"}}}}")
    List<String> findDistinctCategories();

    /**
     * Get distinct brands for faceted search.
     *
     * @return List of unique brands
     */
    @Query("{\"aggs\": {\"brands\": {\"terms\": {\"field\": \"brand\"}}}}")
    List<String> findDistinctBrands();
}
