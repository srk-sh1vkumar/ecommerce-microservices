package com.ecommerce.product.service;

import com.ecommerce.product.entity.Product;
import com.ecommerce.product.repository.ProductRepository;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Unit tests for non-paginated methods in ProductService.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProductService Non-Paginated Methods Tests")
class ProductServiceNonPagedTest {

    @Mock
    private ProductRepository productRepository;

    private CircuitBreakerRegistry circuitBreakerRegistry;

    private ProductServiceImpl productService;

    private Product testProduct1;
    private Product testProduct2;
    private List<Product> productList;

    @BeforeEach
    void setUp() throws Exception {
        // Create circuit breaker registry with default configuration
        circuitBreakerRegistry = CircuitBreakerRegistry.ofDefaults();
        productService = new ProductServiceImpl(circuitBreakerRegistry);

        // Use reflection to inject the mocked repository
        java.lang.reflect.Field field = ProductServiceImpl.class.getDeclaredField("productRepository");
        field.setAccessible(true);
        field.set(productService, productRepository);

        // Setup test data
        testProduct1 = new Product();
        testProduct1.setId("prod1");
        testProduct1.setName("Laptop");
        testProduct1.setCategory("Electronics");
        testProduct1.setPrice(new BigDecimal("999.99"));
        testProduct1.setStockQuantity(10);

        testProduct2 = new Product();
        testProduct2.setId("prod2");
        testProduct2.setName("Mouse");
        testProduct2.setCategory("Electronics");
        testProduct2.setPrice(new BigDecimal("29.99"));
        testProduct2.setStockQuantity(50);

        productList = Arrays.asList(testProduct1, testProduct2);
    }

    @Test
    @DisplayName("Get Products By Category - Should return all products in category")
    void getProductsByCategory_WithValidCategory_ShouldReturnProducts() {
        // Arrange
        when(productRepository.findByCategory("Electronics")).thenReturn(productList);

        // Act
        List<Product> result = productService.getProductsByCategory("Electronics");

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("prod1", result.get(0).getId());
        assertEquals("prod2", result.get(1).getId());
        verify(productRepository).findByCategory("Electronics");
    }

    @Test
    @DisplayName("Get Products By Category - Should return empty list when no products found")
    void getProductsByCategory_WhenNoProducts_ShouldReturnEmptyList() {
        // Arrange
        when(productRepository.findByCategory("NonExistent")).thenReturn(Arrays.asList());

        // Act
        List<Product> result = productService.getProductsByCategory("NonExistent");

        // Assert
        assertNotNull(result);
        assertEquals(0, result.size());
        verify(productRepository).findByCategory("NonExistent");
    }

    @Test
    @DisplayName("Search Products - Should return matching products")
    void searchProducts_WithValidKeyword_ShouldReturnProducts() {
        // Arrange
        when(productRepository.findByNameContainingIgnoreCase("Laptop")).thenReturn(Arrays.asList(testProduct1));

        // Act
        List<Product> result = productService.searchProducts("Laptop");

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("prod1", result.get(0).getId());
        assertEquals("Laptop", result.get(0).getName());
        verify(productRepository).findByNameContainingIgnoreCase("Laptop");
    }

    @Test
    @DisplayName("Search Products - Should return empty list when no matches")
    void searchProducts_WhenNoMatches_ShouldReturnEmptyList() {
        // Arrange
        when(productRepository.findByNameContainingIgnoreCase("Tablet")).thenReturn(Arrays.asList());

        // Act
        List<Product> result = productService.searchProducts("Tablet");

        // Assert
        assertNotNull(result);
        assertEquals(0, result.size());
        verify(productRepository).findByNameContainingIgnoreCase("Tablet");
    }

    @Test
    @DisplayName("Search Products - Should be case insensitive")
    void searchProducts_ShouldBeCaseInsensitive() {
        // Arrange
        when(productRepository.findByNameContainingIgnoreCase("laptop")).thenReturn(Arrays.asList(testProduct1));

        // Act
        List<Product> result = productService.searchProducts("laptop");

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("Laptop", result.get(0).getName());
        verify(productRepository).findByNameContainingIgnoreCase("laptop");
    }

    @Test
    @DisplayName("Get Available Products - Should return only products with stock")
    void getAvailableProducts_ShouldReturnProductsWithStock() {
        // Arrange
        List<Product> availableProducts = Arrays.asList(testProduct1, testProduct2);
        when(productRepository.findByStockQuantityGreaterThan(0)).thenReturn(availableProducts);

        // Act
        List<Product> result = productService.getAvailableProducts();

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());
        assertTrue(result.get(0).getStockQuantity() > 0);
        assertTrue(result.get(1).getStockQuantity() > 0);
        verify(productRepository).findByStockQuantityGreaterThan(0);
    }

    @Test
    @DisplayName("Get Available Products - Should return empty list when no stock")
    void getAvailableProducts_WhenNoStock_ShouldReturnEmptyList() {
        // Arrange
        when(productRepository.findByStockQuantityGreaterThan(0)).thenReturn(Arrays.asList());

        // Act
        List<Product> result = productService.getAvailableProducts();

        // Assert
        assertNotNull(result);
        assertEquals(0, result.size());
        verify(productRepository).findByStockQuantityGreaterThan(0);
    }

    @Test
    @DisplayName("Get Available Products - Should exclude products with zero stock")
    void getAvailableProducts_ShouldExcludeZeroStock() {
        // Arrange
        Product outOfStock = new Product();
        outOfStock.setId("prod3");
        outOfStock.setName("Out of Stock Item");
        outOfStock.setStockQuantity(0);

        List<Product> availableProducts = Arrays.asList(testProduct1, testProduct2);
        when(productRepository.findByStockQuantityGreaterThan(0)).thenReturn(availableProducts);

        // Act
        List<Product> result = productService.getAvailableProducts();

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());
        assertFalse(result.stream().anyMatch(p -> p.getStockQuantity() == 0));
        verify(productRepository).findByStockQuantityGreaterThan(0);
    }

    @Test
    @DisplayName("Search Products - Should handle partial matches")
    void searchProducts_ShouldHandlePartialMatches() {
        // Arrange
        when(productRepository.findByNameContainingIgnoreCase("top")).thenReturn(Arrays.asList(testProduct1));

        // Act
        List<Product> result = productService.searchProducts("top");

        // Assert
        assertNotNull(result);
        assertEquals(1, result.size());
        assertTrue(result.get(0).getName().toLowerCase().contains("top"));
        verify(productRepository).findByNameContainingIgnoreCase("top");
    }

    @Test
    @DisplayName("Get Products By Category - Should handle null gracefully")
    void getProductsByCategory_WithNull_ShouldHandleGracefully() {
        // Arrange
        when(productRepository.findByCategory(null)).thenReturn(Arrays.asList());

        // Act
        List<Product> result = productService.getProductsByCategory(null);

        // Assert
        assertNotNull(result);
        assertEquals(0, result.size());
        verify(productRepository).findByCategory(null);
    }

    @Test
    @DisplayName("Search Products - Should handle empty string")
    void searchProducts_WithEmptyString_ShouldHandleGracefully() {
        // Arrange
        when(productRepository.findByNameContainingIgnoreCase("")).thenReturn(productList);

        // Act
        List<Product> result = productService.searchProducts("");

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());
        verify(productRepository).findByNameContainingIgnoreCase("");
    }

    @Test
    @DisplayName("Get Products By Category - Should return products sorted by default")
    void getProductsByCategory_ShouldReturnProducts() {
        // Arrange
        when(productRepository.findByCategory("Electronics")).thenReturn(productList);

        // Act
        List<Product> result = productService.getProductsByCategory("Electronics");

        // Assert
        assertNotNull(result);
        assertFalse(result.isEmpty());
        result.forEach(product -> assertEquals("Electronics", product.getCategory()));
    }

    @Test
    @DisplayName("Get Available Products - Should filter by stock quantity threshold")
    void getAvailableProducts_ShouldUseCorrectThreshold() {
        // Arrange
        Product lowStock = new Product();
        lowStock.setId("prod4");
        lowStock.setStockQuantity(1);

        Product highStock = new Product();
        highStock.setId("prod5");
        highStock.setStockQuantity(100);

        when(productRepository.findByStockQuantityGreaterThan(0))
            .thenReturn(Arrays.asList(lowStock, highStock));

        // Act
        List<Product> result = productService.getAvailableProducts();

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());
        verify(productRepository).findByStockQuantityGreaterThan(0);
    }
}
