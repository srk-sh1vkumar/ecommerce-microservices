package com.ecommerce.product.service;

import com.ecommerce.product.dto.ProductSearchRequest;
import com.ecommerce.product.dto.ProductSearchResponse;
import com.ecommerce.product.entity.ProductSearchDocument;
import com.ecommerce.product.repository.ProductSearchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.data.elasticsearch.core.query.CriteriaQuery;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ProductSearchService.
 * Tests Elasticsearch search operations.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProductSearchService Tests")
class ProductSearchServiceTest {

    @Mock
    private ProductSearchRepository searchRepository;

    @Mock
    private ElasticsearchOperations elasticsearchOperations;

    @Mock
    private SearchHits<ProductSearchDocument> searchHits;

    @InjectMocks
    private ProductSearchService productSearchService;

    private ProductSearchDocument doc1;
    private ProductSearchDocument doc2;
    private List<ProductSearchDocument> documents;

    @BeforeEach
    void setUp() {
        doc1 = new ProductSearchDocument();
        doc1.setId("prod-1");
        doc1.setName("Gaming Laptop");
        doc1.setDescription("High performance gaming laptop");
        doc1.setPrice(new BigDecimal("1499.99"));
        doc1.setCategory("Electronics");
        doc1.setBrand("ASUS");
        doc1.setRating(4.5);
        doc1.setInStock(true);

        doc2 = new ProductSearchDocument();
        doc2.setId("prod-2");
        doc2.setName("Wireless Mouse");
        doc2.setDescription("Ergonomic wireless mouse");
        doc2.setPrice(new BigDecimal("29.99"));
        doc2.setCategory("Electronics");
        doc2.setBrand("Logitech");
        doc2.setRating(4.2);
        doc2.setInStock(true);

        documents = Arrays.asList(doc1, doc2);
    }

    @Test
    @DisplayName("Search - Should return products matching keyword")
    void search_WithKeyword_ShouldReturnMatchingProducts() {
        // Arrange
        ProductSearchRequest request = new ProductSearchRequest();
        request.setKeyword("laptop");
        request.setPage(0);
        request.setSize(20);

        SearchHit<ProductSearchDocument> hit1 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(doc1);

        when(searchHits.stream()).thenReturn(Arrays.asList(hit1).stream());
        when(searchHits.getTotalHits()).thenReturn(1L);

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenReturn(searchHits);

        // Act
        ProductSearchResponse response = productSearchService.search(request);

        // Assert
        assertNotNull(response);
        assertEquals(1, response.getProducts().size());
        assertEquals("Gaming Laptop", response.getProducts().get(0).getName());
        assertEquals(1L, response.getTotalElements());
        verify(elasticsearchOperations).search(any(CriteriaQuery.class), eq(ProductSearchDocument.class));
    }

    @Test
    @DisplayName("Search - Should handle empty keyword")
    void search_WithEmptyKeyword_ShouldReturnAllProducts() {
        // Arrange
        ProductSearchRequest request = new ProductSearchRequest();
        request.setKeyword("");
        request.setPage(0);
        request.setSize(20);

        SearchHit<ProductSearchDocument> hit1 = mock(SearchHit.class);
        SearchHit<ProductSearchDocument> hit2 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(doc1);
        when(hit2.getContent()).thenReturn(doc2);

        when(searchHits.stream()).thenReturn(Arrays.asList(hit1, hit2).stream());
        when(searchHits.getTotalHits()).thenReturn(2L);

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenReturn(searchHits);

        // Act
        ProductSearchResponse response = productSearchService.search(request);

        // Assert
        assertNotNull(response);
        assertEquals(2, response.getProducts().size());
        assertEquals(2L, response.getTotalElements());
    }

    @Test
    @DisplayName("Search - Should filter by category")
    void search_WithCategory_ShouldReturnFilteredProducts() {
        // Arrange
        ProductSearchRequest request = new ProductSearchRequest();
        request.setCategories(Arrays.asList("Electronics"));
        request.setPage(0);
        request.setSize(20);

        SearchHit<ProductSearchDocument> hit1 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(doc1);

        when(searchHits.stream()).thenReturn(Arrays.asList(hit1).stream());
        when(searchHits.getTotalHits()).thenReturn(1L);

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenReturn(searchHits);

        // Act
        ProductSearchResponse response = productSearchService.search(request);

        // Assert
        assertNotNull(response);
        assertEquals(1, response.getProducts().size());
        assertEquals("Electronics", response.getProducts().get(0).getCategory());
    }

    @Test
    @DisplayName("Search - Should filter by brand")
    void search_WithBrand_ShouldReturnFilteredProducts() {
        // Arrange
        ProductSearchRequest request = new ProductSearchRequest();
        request.setBrands(Arrays.asList("ASUS"));
        request.setPage(0);
        request.setSize(20);

        SearchHit<ProductSearchDocument> hit1 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(doc1);

        when(searchHits.stream()).thenReturn(Arrays.asList(hit1).stream());
        when(searchHits.getTotalHits()).thenReturn(1L);

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenReturn(searchHits);

        // Act
        ProductSearchResponse response = productSearchService.search(request);

        // Assert
        assertNotNull(response);
        assertEquals(1, response.getProducts().size());
        assertEquals("ASUS", response.getProducts().get(0).getBrand());
    }

    @Test
    @DisplayName("Search - Should filter by price range")
    void search_WithPriceRange_ShouldReturnFilteredProducts() {
        // Arrange
        ProductSearchRequest request = new ProductSearchRequest();
        request.setMinPrice(new BigDecimal("1000.00"));
        request.setMaxPrice(new BigDecimal("2000.00"));
        request.setPage(0);
        request.setSize(20);

        SearchHit<ProductSearchDocument> hit1 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(doc1);

        when(searchHits.stream()).thenReturn(Arrays.asList(hit1).stream());
        when(searchHits.getTotalHits()).thenReturn(1L);

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenReturn(searchHits);

        // Act
        ProductSearchResponse response = productSearchService.search(request);

        // Assert
        assertNotNull(response);
        assertEquals(1, response.getProducts().size());
        assertTrue(response.getProducts().get(0).getPrice()
                .compareTo(request.getMinPrice()) >= 0);
    }

    @Test
    @DisplayName("Search - Should filter by stock availability")
    void search_WithInStockOnly_ShouldReturnInStockProducts() {
        // Arrange
        ProductSearchRequest request = new ProductSearchRequest();
        request.setInStockOnly(true);
        request.setPage(0);
        request.setSize(20);

        SearchHit<ProductSearchDocument> hit1 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(doc1);

        when(searchHits.stream()).thenReturn(Arrays.asList(hit1).stream());
        when(searchHits.getTotalHits()).thenReturn(1L);

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenReturn(searchHits);

        // Act
        ProductSearchResponse response = productSearchService.search(request);

        // Assert
        assertNotNull(response);
        assertEquals(1, response.getProducts().size());
        assertTrue(response.getProducts().get(0).getInStock());
    }

    @Test
    @DisplayName("Search - Should filter by minimum rating")
    void search_WithMinRating_ShouldReturnHighRatedProducts() {
        // Arrange
        ProductSearchRequest request = new ProductSearchRequest();
        request.setMinRating(4.0);
        request.setPage(0);
        request.setSize(20);

        SearchHit<ProductSearchDocument> hit1 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(doc1);

        when(searchHits.stream()).thenReturn(Arrays.asList(hit1).stream());
        when(searchHits.getTotalHits()).thenReturn(1L);

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenReturn(searchHits);

        // Act
        ProductSearchResponse response = productSearchService.search(request);

        // Assert
        assertNotNull(response);
        assertEquals(1, response.getProducts().size());
        assertTrue(response.getProducts().get(0).getRating() >= 4.0);
    }

    @Test
    @DisplayName("Search - Should throw exception when search fails")
    void search_WhenSearchFails_ShouldThrowException() {
        // Arrange
        ProductSearchRequest request = new ProductSearchRequest();
        request.setKeyword("laptop");

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenThrow(new RuntimeException("Elasticsearch connection failed"));

        // Act & Assert
        assertThrows(RuntimeException.class, () -> {
            productSearchService.search(request);
        });
    }

    @Test
    @DisplayName("Quick Search - Should perform simple keyword search")
    void quickSearch_WithKeyword_ShouldReturnResults() {
        // Arrange
        SearchHit<ProductSearchDocument> hit1 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(doc1);

        when(searchHits.stream()).thenReturn(Arrays.asList(hit1).stream());
        when(searchHits.getTotalHits()).thenReturn(1L);

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenReturn(searchHits);

        // Act
        ProductSearchResponse response = productSearchService.quickSearch("laptop", 0, 20);

        // Assert
        assertNotNull(response);
        assertEquals(1, response.getProducts().size());
        assertEquals("Gaming Laptop", response.getProducts().get(0).getName());
    }

    @Test
    @DisplayName("Search By Category - Should return products in category")
    void searchByCategory_WithValidCategory_ShouldReturnProducts() {
        // Arrange
        Page<ProductSearchDocument> page = new PageImpl<>(
                Arrays.asList(doc1, doc2),
                PageRequest.of(0, 20),
                2
        );

        when(searchRepository.findByCategory(eq("Electronics"), any(Pageable.class)))
                .thenReturn(page);

        // Act
        ProductSearchResponse response = productSearchService.searchByCategory("Electronics", 0, 20);

        // Assert
        assertNotNull(response);
        assertEquals(2, response.getProducts().size());
        assertEquals(2L, response.getTotalElements());
        assertEquals(1, response.getTotalPages());
        verify(searchRepository).findByCategory(eq("Electronics"), any(Pageable.class));
    }

    @Test
    @DisplayName("Search By Category - Should handle empty category")
    void searchByCategory_WithEmptyCategory_ShouldReturnEmptyResults() {
        // Arrange
        Page<ProductSearchDocument> page = new PageImpl<>(
                Arrays.asList(),
                PageRequest.of(0, 20),
                0
        );

        when(searchRepository.findByCategory(eq("NonExistent"), any(Pageable.class)))
                .thenReturn(page);

        // Act
        ProductSearchResponse response = productSearchService.searchByCategory("NonExistent", 0, 20);

        // Assert
        assertNotNull(response);
        assertEquals(0, response.getProducts().size());
        assertEquals(0L, response.getTotalElements());
    }

    @Test
    @DisplayName("Get Suggestions - Should return product name suggestions")
    void getSuggestions_WithPrefix_ShouldReturnSuggestions() {
        // Arrange
        Page<ProductSearchDocument> page = new PageImpl<>(
                Arrays.asList(doc1),
                PageRequest.of(0, 5),
                1
        );

        when(searchRepository.findByNameContainingOrDescriptionContaining(
                eq("lap"), eq("lap"), any(Pageable.class)))
                .thenReturn(page);

        // Act
        List<String> suggestions = productSearchService.getSuggestions("lap", 5);

        // Assert
        assertNotNull(suggestions);
        assertEquals(1, suggestions.size());
        assertEquals("Gaming Laptop", suggestions.get(0));
        verify(searchRepository).findByNameContainingOrDescriptionContaining(
                eq("lap"), eq("lap"), any(Pageable.class));
    }

    @Test
    @DisplayName("Get Suggestions - Should return empty list when no matches")
    void getSuggestions_WithNoMatches_ShouldReturnEmptyList() {
        // Arrange
        Page<ProductSearchDocument> page = new PageImpl<>(
                Arrays.asList(),
                PageRequest.of(0, 5),
                0
        );

        when(searchRepository.findByNameContainingOrDescriptionContaining(
                eq("xyz"), eq("xyz"), any(Pageable.class)))
                .thenReturn(page);

        // Act
        List<String> suggestions = productSearchService.getSuggestions("xyz", 5);

        // Assert
        assertNotNull(suggestions);
        assertEquals(0, suggestions.size());
    }

    @Test
    @DisplayName("Get Suggestions - Should handle search failure gracefully")
    void getSuggestions_WhenSearchFails_ShouldReturnEmptyList() {
        // Arrange
        when(searchRepository.findByNameContainingOrDescriptionContaining(
                anyString(), anyString(), any(Pageable.class)))
                .thenThrow(new RuntimeException("Search failed"));

        // Act
        List<String> suggestions = productSearchService.getSuggestions("lap", 5);

        // Assert
        assertNotNull(suggestions);
        assertEquals(0, suggestions.size());
    }

    @Test
    @DisplayName("Get Suggestions - Should limit results to specified count")
    void getSuggestions_ShouldRespectLimit() {
        // Arrange
        ProductSearchDocument doc3 = new ProductSearchDocument();
        doc3.setId("prod-3");
        doc3.setName("Gaming Laptop Pro");

        Page<ProductSearchDocument> page = new PageImpl<>(
                Arrays.asList(doc1, doc3),
                PageRequest.of(0, 2),
                2
        );

        when(searchRepository.findByNameContainingOrDescriptionContaining(
                eq("lap"), eq("lap"), any(Pageable.class)))
                .thenReturn(page);

        // Act
        List<String> suggestions = productSearchService.getSuggestions("lap", 2);

        // Assert
        assertNotNull(suggestions);
        assertTrue(suggestions.size() <= 2);
    }

    @Test
    @DisplayName("Search - Should calculate correct pagination")
    void search_ShouldCalculateCorrectPagination() {
        // Arrange
        ProductSearchRequest request = new ProductSearchRequest();
        request.setKeyword("laptop");
        request.setPage(0);
        request.setSize(10);

        SearchHit<ProductSearchDocument> hit1 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(doc1);

        when(searchHits.stream()).thenReturn(Arrays.asList(hit1).stream());
        when(searchHits.getTotalHits()).thenReturn(25L); // 25 total results

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenReturn(searchHits);

        // Act
        ProductSearchResponse response = productSearchService.search(request);

        // Assert
        assertNotNull(response);
        assertEquals(25L, response.getTotalElements());
        assertEquals(3, response.getTotalPages()); // Math.ceil(25/10) = 3
        assertEquals(0, response.getCurrentPage());
        assertEquals(10, response.getPageSize());
    }

    @Test
    @DisplayName("Search - Should handle complex multi-filter query")
    void search_WithMultipleFilters_ShouldReturnFilteredResults() {
        // Arrange
        ProductSearchRequest request = new ProductSearchRequest();
        request.setKeyword("laptop");
        request.setCategories(Arrays.asList("Electronics"));
        request.setBrands(Arrays.asList("ASUS"));
        request.setMinPrice(new BigDecimal("1000.00"));
        request.setMaxPrice(new BigDecimal("2000.00"));
        request.setInStockOnly(true);
        request.setMinRating(4.0);
        request.setSortBy("price_desc");
        request.setPage(0);
        request.setSize(20);

        SearchHit<ProductSearchDocument> hit1 = mock(SearchHit.class);
        when(hit1.getContent()).thenReturn(doc1);

        when(searchHits.stream()).thenReturn(Arrays.asList(hit1).stream());
        when(searchHits.getTotalHits()).thenReturn(1L);

        when(elasticsearchOperations.search(any(CriteriaQuery.class), eq(ProductSearchDocument.class)))
                .thenReturn(searchHits);

        // Act
        ProductSearchResponse response = productSearchService.search(request);

        // Assert
        assertNotNull(response);
        assertEquals(1, response.getProducts().size());
        ProductSearchDocument result = response.getProducts().get(0);
        assertEquals("Gaming Laptop", result.getName());
        assertEquals("Electronics", result.getCategory());
        assertEquals("ASUS", result.getBrand());
        assertTrue(result.getPrice().compareTo(request.getMinPrice()) >= 0);
        assertTrue(result.getPrice().compareTo(request.getMaxPrice()) <= 0);
        assertTrue(result.getInStock());
        assertTrue(result.getRating() >= 4.0);
    }
}
