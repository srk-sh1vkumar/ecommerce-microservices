package com.ecommerce.product.dto;

import com.ecommerce.product.entity.ProductSearchDocument;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for ProductSearchResponse DTO.
 */
class ProductSearchResponseTest {

    @Test
    void testDefaultConstructor() {
        ProductSearchResponse response = new ProductSearchResponse();
        assertNotNull(response);
        assertNull(response.getProducts());
        assertEquals(0, response.getTotalElements());
        assertEquals(0, response.getTotalPages());
        assertEquals(0, response.getCurrentPage());
        assertEquals(0, response.getPageSize());
    }

    @Test
    void testParameterizedConstructor() {
        List<ProductSearchDocument> products = new ArrayList<>();
        ProductSearchDocument doc = new ProductSearchDocument();
        doc.setId("prod-1");
        doc.setName("Test Product");
        products.add(doc);

        ProductSearchResponse response = new ProductSearchResponse(
                products,
                100L,
                5,
                2,
                20
        );

        assertEquals(products, response.getProducts());
        assertEquals(100L, response.getTotalElements());
        assertEquals(5, response.getTotalPages());
        assertEquals(2, response.getCurrentPage());
        assertEquals(20, response.getPageSize());
    }

    @Test
    void testProductsGetterAndSetter() {
        ProductSearchResponse response = new ProductSearchResponse();
        List<ProductSearchDocument> products = new ArrayList<>();

        ProductSearchDocument doc1 = new ProductSearchDocument();
        doc1.setId("prod-1");
        doc1.setName("Product 1");

        ProductSearchDocument doc2 = new ProductSearchDocument();
        doc2.setId("prod-2");
        doc2.setName("Product 2");

        products.add(doc1);
        products.add(doc2);

        response.setProducts(products);

        assertEquals(2, response.getProducts().size());
        assertEquals("prod-1", response.getProducts().get(0).getId());
        assertEquals("prod-2", response.getProducts().get(1).getId());
    }

    @Test
    void testTotalElementsGetterAndSetter() {
        ProductSearchResponse response = new ProductSearchResponse();
        response.setTotalElements(250L);
        assertEquals(250L, response.getTotalElements());
    }

    @Test
    void testTotalPagesGetterAndSetter() {
        ProductSearchResponse response = new ProductSearchResponse();
        response.setTotalPages(13);
        assertEquals(13, response.getTotalPages());
    }

    @Test
    void testCurrentPageGetterAndSetter() {
        ProductSearchResponse response = new ProductSearchResponse();
        response.setCurrentPage(5);
        assertEquals(5, response.getCurrentPage());
    }

    @Test
    void testPageSizeGetterAndSetter() {
        ProductSearchResponse response = new ProductSearchResponse();
        response.setPageSize(50);
        assertEquals(50, response.getPageSize());
    }

    @Test
    void testCategoryFacetsGetterAndSetter() {
        ProductSearchResponse response = new ProductSearchResponse();
        Map<String, Long> categoryFacets = new HashMap<>();
        categoryFacets.put("Electronics", 45L);
        categoryFacets.put("Clothing", 32L);
        categoryFacets.put("Books", 18L);

        response.setCategoryFacets(categoryFacets);

        assertEquals(3, response.getCategoryFacets().size());
        assertEquals(45L, response.getCategoryFacets().get("Electronics"));
        assertEquals(32L, response.getCategoryFacets().get("Clothing"));
        assertEquals(18L, response.getCategoryFacets().get("Books"));
    }

    @Test
    void testBrandFacetsGetterAndSetter() {
        ProductSearchResponse response = new ProductSearchResponse();
        Map<String, Long> brandFacets = new HashMap<>();
        brandFacets.put("Apple", 25L);
        brandFacets.put("Samsung", 30L);
        brandFacets.put("Sony", 15L);

        response.setBrandFacets(brandFacets);

        assertEquals(3, response.getBrandFacets().size());
        assertEquals(25L, response.getBrandFacets().get("Apple"));
        assertEquals(30L, response.getBrandFacets().get("Samsung"));
        assertEquals(15L, response.getBrandFacets().get("Sony"));
    }

    @Test
    void testPriceRangeGetterAndSetter() {
        ProductSearchResponse response = new ProductSearchResponse();
        ProductSearchResponse.PriceRange priceRange = new ProductSearchResponse.PriceRange(10.0, 1000.0);

        response.setPriceRange(priceRange);

        assertNotNull(response.getPriceRange());
        assertEquals(10.0, response.getPriceRange().getMin());
        assertEquals(1000.0, response.getPriceRange().getMax());
    }

    @Test
    void testEmptyProductsList() {
        ProductSearchResponse response = new ProductSearchResponse();
        response.setProducts(new ArrayList<>());
        response.setTotalElements(0L);
        response.setTotalPages(0);
        response.setCurrentPage(0);
        response.setPageSize(20);

        assertNotNull(response.getProducts());
        assertEquals(0, response.getProducts().size());
        assertEquals(0L, response.getTotalElements());
        assertEquals(0, response.getTotalPages());
    }

    @Test
    void testCompleteSearchResponse() {
        // Build a complete search response with all fields populated
        List<ProductSearchDocument> products = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            ProductSearchDocument doc = new ProductSearchDocument();
            doc.setId("prod-" + i);
            doc.setName("Product " + i);
            products.add(doc);
        }

        Map<String, Long> categoryFacets = new HashMap<>();
        categoryFacets.put("Electronics", 45L);
        categoryFacets.put("Books", 25L);

        Map<String, Long> brandFacets = new HashMap<>();
        brandFacets.put("Brand A", 30L);
        brandFacets.put("Brand B", 40L);

        ProductSearchResponse.PriceRange priceRange = new ProductSearchResponse.PriceRange(9.99, 999.99);

        ProductSearchResponse response = new ProductSearchResponse(products, 125L, 25, 3, 5);
        response.setCategoryFacets(categoryFacets);
        response.setBrandFacets(brandFacets);
        response.setPriceRange(priceRange);

        // Verify all fields
        assertEquals(5, response.getProducts().size());
        assertEquals(125L, response.getTotalElements());
        assertEquals(25, response.getTotalPages());
        assertEquals(3, response.getCurrentPage());
        assertEquals(5, response.getPageSize());
        assertEquals(2, response.getCategoryFacets().size());
        assertEquals(2, response.getBrandFacets().size());
        assertEquals(9.99, response.getPriceRange().getMin());
        assertEquals(999.99, response.getPriceRange().getMax());
    }

    // Tests for inner PriceRange class

    @Test
    void testPriceRangeDefaultConstructor() {
        ProductSearchResponse.PriceRange priceRange = new ProductSearchResponse.PriceRange();
        assertNotNull(priceRange);
        assertNull(priceRange.getMin());
        assertNull(priceRange.getMax());
    }

    @Test
    void testPriceRangeParameterizedConstructor() {
        ProductSearchResponse.PriceRange priceRange = new ProductSearchResponse.PriceRange(50.0, 500.0);
        assertEquals(50.0, priceRange.getMin());
        assertEquals(500.0, priceRange.getMax());
    }

    @Test
    void testPriceRangeMinGetterAndSetter() {
        ProductSearchResponse.PriceRange priceRange = new ProductSearchResponse.PriceRange();
        priceRange.setMin(25.50);
        assertEquals(25.50, priceRange.getMin());
    }

    @Test
    void testPriceRangeMaxGetterAndSetter() {
        ProductSearchResponse.PriceRange priceRange = new ProductSearchResponse.PriceRange();
        priceRange.setMax(1500.75);
        assertEquals(1500.75, priceRange.getMax());
    }

    @Test
    void testPriceRangeWithZeroValues() {
        ProductSearchResponse.PriceRange priceRange = new ProductSearchResponse.PriceRange(0.0, 0.0);
        assertEquals(0.0, priceRange.getMin());
        assertEquals(0.0, priceRange.getMax());
    }

    @Test
    void testPriceRangeWithNullValues() {
        ProductSearchResponse.PriceRange priceRange = new ProductSearchResponse.PriceRange();
        priceRange.setMin(null);
        priceRange.setMax(null);
        assertNull(priceRange.getMin());
        assertNull(priceRange.getMax());
    }

    @Test
    void testPaginationCalculations() {
        // Test pagination metadata
        ProductSearchResponse response = new ProductSearchResponse();
        response.setTotalElements(247L);
        response.setPageSize(20);
        response.setTotalPages((int) Math.ceil(247.0 / 20.0)); // = 13 pages
        response.setCurrentPage(5);

        assertEquals(247L, response.getTotalElements());
        assertEquals(20, response.getPageSize());
        assertEquals(13, response.getTotalPages());
        assertEquals(5, response.getCurrentPage());

        // Verify calculation: page 5 should show items 100-119 (0-indexed)
        // (page 0 = items 0-19, page 1 = items 20-39, ..., page 5 = items 100-119)
    }

    @Test
    void testFacetsCanBeNull() {
        ProductSearchResponse response = new ProductSearchResponse();
        // Facets can be null if not requested
        assertNull(response.getCategoryFacets());
        assertNull(response.getBrandFacets());
        assertNull(response.getPriceRange());
    }

    @Test
    void testEmptyFacets() {
        ProductSearchResponse response = new ProductSearchResponse();
        response.setCategoryFacets(new HashMap<>());
        response.setBrandFacets(new HashMap<>());

        assertNotNull(response.getCategoryFacets());
        assertNotNull(response.getBrandFacets());
        assertEquals(0, response.getCategoryFacets().size());
        assertEquals(0, response.getBrandFacets().size());
    }

    @Test
    void testLargeDataSet() {
        // Test with large dataset
        List<ProductSearchDocument> products = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            ProductSearchDocument doc = new ProductSearchDocument();
            doc.setId("prod-" + i);
            products.add(doc);
        }

        ProductSearchResponse response = new ProductSearchResponse();
        response.setProducts(products);
        response.setTotalElements(10000L);
        response.setPageSize(100);
        response.setTotalPages(100);
        response.setCurrentPage(50);

        assertEquals(100, response.getProducts().size());
        assertEquals(10000L, response.getTotalElements());
        assertEquals(100, response.getPageSize());
        assertEquals(100, response.getTotalPages());
        assertEquals(50, response.getCurrentPage());
    }
}
