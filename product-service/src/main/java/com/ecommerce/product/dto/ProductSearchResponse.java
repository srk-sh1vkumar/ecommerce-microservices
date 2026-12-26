package com.ecommerce.product.dto;

import com.ecommerce.product.entity.ProductSearchDocument;

import java.util.List;
import java.util.Map;

/**
 * DTO for product search results with pagination and facets.
 */
public class ProductSearchResponse {

    private List<ProductSearchDocument> products;
    private long totalElements;
    private int totalPages;
    private int currentPage;
    private int pageSize;
    private Map<String, Long> categoryFacets;  // Category -> Count
    private Map<String, Long> brandFacets;     // Brand -> Count
    private PriceRange priceRange;

    public ProductSearchResponse() {
    }

    public ProductSearchResponse(List<ProductSearchDocument> products,
                                  long totalElements,
                                  int totalPages,
                                  int currentPage,
                                  int pageSize) {
        this.products = products;
        this.totalElements = totalElements;
        this.totalPages = totalPages;
        this.currentPage = currentPage;
        this.pageSize = pageSize;
    }

    // Getters and Setters

    public List<ProductSearchDocument> getProducts() {
        return products;
    }

    public void setProducts(List<ProductSearchDocument> products) {
        this.products = products;
    }

    public long getTotalElements() {
        return totalElements;
    }

    public void setTotalElements(long totalElements) {
        this.totalElements = totalElements;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public void setTotalPages(int totalPages) {
        this.totalPages = totalPages;
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public void setCurrentPage(int currentPage) {
        this.currentPage = currentPage;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }

    public Map<String, Long> getCategoryFacets() {
        return categoryFacets;
    }

    public void setCategoryFacets(Map<String, Long> categoryFacets) {
        this.categoryFacets = categoryFacets;
    }

    public Map<String, Long> getBrandFacets() {
        return brandFacets;
    }

    public void setBrandFacets(Map<String, Long> brandFacets) {
        this.brandFacets = brandFacets;
    }

    public PriceRange getPriceRange() {
        return priceRange;
    }

    public void setPriceRange(PriceRange priceRange) {
        this.priceRange = priceRange;
    }

    /**
     * Inner class for price range metadata.
     */
    public static class PriceRange {
        private Double min;
        private Double max;

        public PriceRange() {
        }

        public PriceRange(Double min, Double max) {
            this.min = min;
            this.max = max;
        }

        public Double getMin() {
            return min;
        }

        public void setMin(Double min) {
            this.min = min;
        }

        public Double getMax() {
            return max;
        }

        public void setMax(Double max) {
            this.max = max;
        }
    }
}
