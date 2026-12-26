package com.ecommerce.product.service;

import com.ecommerce.product.dto.ProductSearchRequest;
import com.ecommerce.product.dto.ProductSearchResponse;
import com.ecommerce.product.entity.ProductSearchDocument;
import com.ecommerce.product.repository.ProductSearchRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.Criteria;
import org.springframework.data.elasticsearch.core.query.CriteriaQuery;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Service for advanced product search using Elasticsearch.
 *
 * Provides full-text search, filtering, faceted search, and sorting.
 */
@Service
public class ProductSearchService {

    private static final Logger logger = LoggerFactory.getLogger(ProductSearchService.class);

    private final ProductSearchRepository searchRepository;
    private final ElasticsearchOperations elasticsearchOperations;

    public ProductSearchService(ProductSearchRepository searchRepository,
                                 ElasticsearchOperations elasticsearchOperations) {
        this.searchRepository = searchRepository;
        this.elasticsearchOperations = elasticsearchOperations;
    }

    /**
     * Perform advanced product search with filtering and sorting.
     *
     * @param request Search parameters
     * @return Search results with pagination and facets
     */
    public ProductSearchResponse search(ProductSearchRequest request) {
        logger.info("Executing product search: keyword={}, categories={}, brands={}, priceRange=[{},{}]",
                request.getKeyword(), request.getCategories(), request.getBrands(),
                request.getMinPrice(), request.getMaxPrice());

        try {
            // Build criteria query
            Criteria criteria = buildSearchCriteria(request);
            CriteriaQuery query = new CriteriaQuery(criteria);

            // Add pagination
            Pageable pageable = buildPageable(request);
            query.setPageable(pageable);

            // Execute search
            SearchHits<ProductSearchDocument> searchHits =
                    elasticsearchOperations.search(query, ProductSearchDocument.class);

            // Convert to list
            List<ProductSearchDocument> products = searchHits.stream()
                    .map(hit -> hit.getContent())
                    .collect(Collectors.toList());

            // Build response
            ProductSearchResponse response = new ProductSearchResponse(
                    products,
                    searchHits.getTotalHits(),
                    (int) Math.ceil((double) searchHits.getTotalHits() / request.getSize()),
                    request.getPage(),
                    request.getSize()
            );

            // Add facets if no specific filters applied
            if (shouldIncludeFacets(request)) {
                response.setCategoryFacets(getCategoryFacets());
                response.setBrandFacets(getBrandFacets());
                response.setPriceRange(getPriceRange());
            }

            logger.info("Search completed: found {} results", searchHits.getTotalHits());
            return response;

        } catch (Exception e) {
            logger.error("Search failed", e);
            throw new RuntimeException("Failed to execute search", e);
        }
    }

    /**
     * Build Elasticsearch criteria from search request.
     */
    private Criteria buildSearchCriteria(ProductSearchRequest request) {
        Criteria criteria = new Criteria();

        // Full-text search on name and description
        if (request.getKeyword() != null && !request.getKeyword().trim().isEmpty()) {
            criteria = criteria.and(
                    new Criteria("name").contains(request.getKeyword())
                            .or(new Criteria("description").contains(request.getKeyword()))
            );
        }

        // Category filter
        if (request.getCategories() != null && !request.getCategories().isEmpty()) {
            criteria = criteria.and(new Criteria("category").in(request.getCategories()));
        }

        // Brand filter
        if (request.getBrands() != null && !request.getBrands().isEmpty()) {
            criteria = criteria.and(new Criteria("brand").in(request.getBrands()));
        }

        // Price range filter
        if (request.getMinPrice() != null) {
            criteria = criteria.and(new Criteria("price").greaterThanEqual(request.getMinPrice()));
        }
        if (request.getMaxPrice() != null) {
            criteria = criteria.and(new Criteria("price").lessThanEqual(request.getMaxPrice()));
        }

        // In stock filter
        if (request.getInStockOnly() != null && request.getInStockOnly()) {
            criteria = criteria.and(new Criteria("inStock").is(true));
        }

        // Rating filter
        if (request.getMinRating() != null) {
            criteria = criteria.and(new Criteria("rating").greaterThanEqual(request.getMinRating()));
        }

        return criteria;
    }

    /**
     * Build pageable with sorting.
     */
    private Pageable buildPageable(ProductSearchRequest request) {
        Sort sort = getSortOrder(request.getSortBy());
        return PageRequest.of(request.getPage(), request.getSize(), sort);
    }

    /**
     * Determine sort order based on sortBy parameter.
     */
    private Sort getSortOrder(String sortBy) {
        switch (sortBy.toLowerCase()) {
            case "price_asc":
                return Sort.by(Sort.Direction.ASC, "price");
            case "price_desc":
                return Sort.by(Sort.Direction.DESC, "price");
            case "rating":
                return Sort.by(Sort.Direction.DESC, "rating");
            case "popularity":
                return Sort.by(Sort.Direction.DESC, "popularity");
            case "newest":
                return Sort.by(Sort.Direction.DESC, "createdAt");
            case "relevance":
            default:
                return Sort.by(Sort.Direction.DESC, "_score");
        }
    }

    /**
     * Check if facets should be included in response.
     * Facets are most useful when no specific filters are applied.
     */
    private boolean shouldIncludeFacets(ProductSearchRequest request) {
        return (request.getCategories() == null || request.getCategories().isEmpty()) &&
               (request.getBrands() == null || request.getBrands().isEmpty());
    }

    /**
     * Get category facets (aggregation of product counts per category).
     */
    private Map<String, Long> getCategoryFacets() {
        // Simplified - in production, use Elasticsearch aggregations
        Map<String, Long> facets = new HashMap<>();
        try {
            Page<ProductSearchDocument> electronics = searchRepository.findByCategory("Electronics", PageRequest.of(0, 1));
            Page<ProductSearchDocument> clothing = searchRepository.findByCategory("Clothing", PageRequest.of(0, 1));
            Page<ProductSearchDocument> books = searchRepository.findByCategory("Books", PageRequest.of(0, 1));

            facets.put("Electronics", electronics.getTotalElements());
            facets.put("Clothing", clothing.getTotalElements());
            facets.put("Books", books.getTotalElements());
        } catch (Exception e) {
            logger.warn("Failed to fetch category facets", e);
        }
        return facets;
    }

    /**
     * Get brand facets (aggregation of product counts per brand).
     */
    private Map<String, Long> getBrandFacets() {
        // Simplified - in production, use Elasticsearch aggregations
        Map<String, Long> facets = new HashMap<>();
        // TODO: Implement proper aggregation query
        return facets;
    }

    /**
     * Get price range (min/max prices in index).
     */
    private ProductSearchResponse.PriceRange getPriceRange() {
        // Simplified - in production, use Elasticsearch aggregations
        try {
            Page<ProductSearchDocument> minPricePage = searchRepository.findAll(
                    PageRequest.of(0, 1, Sort.by(Sort.Direction.ASC, "price")));
            Page<ProductSearchDocument> maxPricePage = searchRepository.findAll(
                    PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "price")));

            Double min = minPricePage.hasContent() ?
                    minPricePage.getContent().get(0).getPrice().doubleValue() : 0.0;
            Double max = maxPricePage.hasContent() ?
                    maxPricePage.getContent().get(0).getPrice().doubleValue() : 0.0;

            return new ProductSearchResponse.PriceRange(min, max);
        } catch (Exception e) {
            logger.warn("Failed to fetch price range", e);
            return new ProductSearchResponse.PriceRange(0.0, 0.0);
        }
    }

    /**
     * Simple keyword search for quick queries.
     *
     * @param keyword Search keyword
     * @param page Page number
     * @param size Page size
     * @return Search results
     */
    public ProductSearchResponse quickSearch(String keyword, int page, int size) {
        ProductSearchRequest request = new ProductSearchRequest();
        request.setKeyword(keyword);
        request.setPage(page);
        request.setSize(size);
        return search(request);
    }

    /**
     * Get products by category with pagination.
     *
     * @param category Category name
     * @param page Page number
     * @param size Page size
     * @return Products in category
     */
    public ProductSearchResponse searchByCategory(String category, int page, int size) {
        Page<ProductSearchDocument> result = searchRepository.findByCategory(
                category, PageRequest.of(page, size));

        return new ProductSearchResponse(
                result.getContent(),
                result.getTotalElements(),
                result.getTotalPages(),
                page,
                size
        );
    }

    /**
     * Get product name suggestions for autocomplete.
     *
     * @param prefix Search prefix
     * @param limit Maximum number of suggestions
     * @return List of suggested product names
     */
    public List<String> getSuggestions(String prefix, int limit) {
        try {
            // Search products by name prefix
            Page<ProductSearchDocument> results = searchRepository.findByNameContainingOrDescriptionContaining(
                    prefix, prefix, PageRequest.of(0, limit));

            // Extract unique product names
            return results.getContent().stream()
                    .map(ProductSearchDocument::getName)
                    .distinct()
                    .limit(limit)
                    .collect(Collectors.toList());

        } catch (Exception e) {
            logger.error("Failed to get suggestions for prefix: {}", prefix, e);
            return List.of();
        }
    }
}
