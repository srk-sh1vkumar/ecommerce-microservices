package com.ecommerce.product.dto;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for ProductSearchRequest DTO.
 */
class ProductSearchRequestTest {

    @Test
    void testDefaultConstructor() {
        ProductSearchRequest request = new ProductSearchRequest();
        assertNotNull(request);
        assertEquals("relevance", request.getSortBy(), "Default sortBy should be 'relevance'");
        assertEquals(0, request.getPage(), "Default page should be 0");
        assertEquals(20, request.getSize(), "Default size should be 20");
    }

    @Test
    void testKeywordGetterAndSetter() {
        ProductSearchRequest request = new ProductSearchRequest();
        String keyword = "laptop";
        request.setKeyword(keyword);
        assertEquals(keyword, request.getKeyword());
    }

    @Test
    void testCategoriesGetterAndSetter() {
        ProductSearchRequest request = new ProductSearchRequest();
        List<String> categories = Arrays.asList("Electronics", "Computers");
        request.setCategories(categories);
        assertEquals(categories, request.getCategories());
        assertEquals(2, request.getCategories().size());
    }

    @Test
    void testBrandsGetterAndSetter() {
        ProductSearchRequest request = new ProductSearchRequest();
        List<String> brands = Arrays.asList("Apple", "Dell", "HP");
        request.setBrands(brands);
        assertEquals(brands, request.getBrands());
        assertEquals(3, request.getBrands().size());
    }

    @Test
    void testMinPriceGetterAndSetter() {
        ProductSearchRequest request = new ProductSearchRequest();
        BigDecimal minPrice = new BigDecimal("100.00");
        request.setMinPrice(minPrice);
        assertEquals(minPrice, request.getMinPrice());
    }

    @Test
    void testMaxPriceGetterAndSetter() {
        ProductSearchRequest request = new ProductSearchRequest();
        BigDecimal maxPrice = new BigDecimal("5000.00");
        request.setMaxPrice(maxPrice);
        assertEquals(maxPrice, request.getMaxPrice());
    }

    @Test
    void testInStockOnlyGetterAndSetter() {
        ProductSearchRequest request = new ProductSearchRequest();
        request.setInStockOnly(true);
        assertTrue(request.getInStockOnly());

        request.setInStockOnly(false);
        assertFalse(request.getInStockOnly());
    }

    @Test
    void testMinRatingGetterAndSetter() {
        ProductSearchRequest request = new ProductSearchRequest();
        Double minRating = 4.5;
        request.setMinRating(minRating);
        assertEquals(minRating, request.getMinRating());
    }

    @Test
    void testSortByGetterAndSetter() {
        ProductSearchRequest request = new ProductSearchRequest();

        // Test various sort options
        request.setSortBy("price_asc");
        assertEquals("price_asc", request.getSortBy());

        request.setSortBy("price_desc");
        assertEquals("price_desc", request.getSortBy());

        request.setSortBy("rating");
        assertEquals("rating", request.getSortBy());

        request.setSortBy("popularity");
        assertEquals("popularity", request.getSortBy());

        request.setSortBy("newest");
        assertEquals("newest", request.getSortBy());
    }

    @Test
    void testPageGetterAndSetter() {
        ProductSearchRequest request = new ProductSearchRequest();
        request.setPage(5);
        assertEquals(5, request.getPage());
    }

    @Test
    void testSizeGetterAndSetter() {
        ProductSearchRequest request = new ProductSearchRequest();
        request.setSize(50);
        assertEquals(50, request.getSize());
    }

    @Test
    void testCompleteSearchRequest() {
        // Test a fully populated search request
        ProductSearchRequest request = new ProductSearchRequest();
        request.setKeyword("gaming laptop");
        request.setCategories(Arrays.asList("Electronics", "Gaming"));
        request.setBrands(Arrays.asList("ASUS", "MSI"));
        request.setMinPrice(new BigDecimal("1000.00"));
        request.setMaxPrice(new BigDecimal("3000.00"));
        request.setInStockOnly(true);
        request.setMinRating(4.0);
        request.setSortBy("price_desc");
        request.setPage(2);
        request.setSize(15);

        assertEquals("gaming laptop", request.getKeyword());
        assertEquals(2, request.getCategories().size());
        assertEquals(2, request.getBrands().size());
        assertEquals(new BigDecimal("1000.00"), request.getMinPrice());
        assertEquals(new BigDecimal("3000.00"), request.getMaxPrice());
        assertTrue(request.getInStockOnly());
        assertEquals(4.0, request.getMinRating());
        assertEquals("price_desc", request.getSortBy());
        assertEquals(2, request.getPage());
        assertEquals(15, request.getSize());
    }

    @Test
    void testNullValues() {
        ProductSearchRequest request = new ProductSearchRequest();
        // All optional fields can be null
        assertNull(request.getKeyword());
        assertNull(request.getCategories());
        assertNull(request.getBrands());
        assertNull(request.getMinPrice());
        assertNull(request.getMaxPrice());
        assertNull(request.getInStockOnly());
        assertNull(request.getMinRating());
    }

    @Test
    void testEmptyCollections() {
        ProductSearchRequest request = new ProductSearchRequest();
        request.setCategories(Arrays.asList());
        request.setBrands(Arrays.asList());

        assertNotNull(request.getCategories());
        assertNotNull(request.getBrands());
        assertEquals(0, request.getCategories().size());
        assertEquals(0, request.getBrands().size());
    }

    @Test
    void testPriceRangeVariations() {
        ProductSearchRequest request = new ProductSearchRequest();

        // Only min price
        request.setMinPrice(new BigDecimal("50.00"));
        assertEquals(new BigDecimal("50.00"), request.getMinPrice());
        assertNull(request.getMaxPrice());

        // Only max price
        request.setMinPrice(null);
        request.setMaxPrice(new BigDecimal("200.00"));
        assertNull(request.getMinPrice());
        assertEquals(new BigDecimal("200.00"), request.getMaxPrice());

        // Both min and max
        request.setMinPrice(new BigDecimal("50.00"));
        request.setMaxPrice(new BigDecimal("200.00"));
        assertEquals(new BigDecimal("50.00"), request.getMinPrice());
        assertEquals(new BigDecimal("200.00"), request.getMaxPrice());
    }

    @Test
    void testPaginationDefaults() {
        ProductSearchRequest request = new ProductSearchRequest();
        // Verify pagination defaults
        assertEquals(0, request.getPage(), "Default page should be 0 (first page)");
        assertEquals(20, request.getSize(), "Default size should be 20 items per page");
    }

    @Test
    void testPaginationCalculations() {
        ProductSearchRequest request = new ProductSearchRequest();

        // Page 0, size 20 = items 0-19
        request.setPage(0);
        request.setSize(20);
        assertEquals(0, request.getPage());
        assertEquals(20, request.getSize());

        // Page 1, size 20 = items 20-39
        request.setPage(1);
        assertEquals(1, request.getPage());

        // Page 2, size 50 = items 100-149
        request.setPage(2);
        request.setSize(50);
        assertEquals(2, request.getPage());
        assertEquals(50, request.getSize());
    }
}
