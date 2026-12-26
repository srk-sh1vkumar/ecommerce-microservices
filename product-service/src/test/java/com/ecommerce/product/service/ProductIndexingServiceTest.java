package com.ecommerce.product.service;

import com.ecommerce.product.entity.Product;
import com.ecommerce.product.entity.ProductSearchDocument;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.repository.ProductSearchRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ProductIndexingService.
 * Tests Elasticsearch indexing operations.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProductIndexingService Tests")
class ProductIndexingServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductSearchRepository searchRepository;

    @InjectMocks
    private ProductIndexingService productIndexingService;

    private Product testProduct;
    private ProductSearchDocument testSearchDoc;

    @BeforeEach
    void setUp() {
        testProduct = new Product();
        testProduct.setId("prod-1");
        testProduct.setName("Test Laptop");
        testProduct.setDescription("High performance laptop");
        testProduct.setPrice(new BigDecimal("999.99"));
        testProduct.setCategory("Electronics");
        testProduct.setStockQuantity(10);

        testSearchDoc = new ProductSearchDocument();
        testSearchDoc.setId("prod-1");
        testSearchDoc.setName("Test Laptop");
        testSearchDoc.setDescription("High performance laptop");
        testSearchDoc.setPrice(new BigDecimal("999.99"));
        testSearchDoc.setCategory("Electronics");
    }

    @Test
    @DisplayName("Index Product - Should successfully index product to Elasticsearch")
    void indexProduct_WithValidProduct_ShouldIndexSuccessfully() {
        // Arrange
        when(searchRepository.save(any(ProductSearchDocument.class))).thenReturn(testSearchDoc);

        // Act
        productIndexingService.indexProduct(testProduct);

        // Assert
        verify(searchRepository).save(any(ProductSearchDocument.class));
    }

    @Test
    @DisplayName("Index Product - Should throw exception when indexing fails")
    void indexProduct_WhenIndexingFails_ShouldThrowException() {
        // Arrange
        when(searchRepository.save(any(ProductSearchDocument.class)))
                .thenThrow(new RuntimeException("Elasticsearch connection failed"));

        // Act & Assert
        assertThrows(RuntimeException.class, () -> {
            productIndexingService.indexProduct(testProduct);
        });

        verify(searchRepository).save(any(ProductSearchDocument.class));
    }

    @Test
    @DisplayName("Update Index - Should update product in Elasticsearch")
    void updateIndex_WithValidProduct_ShouldUpdateSuccessfully() {
        // Arrange
        when(searchRepository.save(any(ProductSearchDocument.class))).thenReturn(testSearchDoc);

        // Act
        productIndexingService.updateIndex(testProduct);

        // Assert
        verify(searchRepository).save(any(ProductSearchDocument.class));
    }

    @Test
    @DisplayName("Delete From Index - Should successfully delete product from index")
    void deleteFromIndex_WithValidProductId_ShouldDeleteSuccessfully() {
        // Arrange
        doNothing().when(searchRepository).deleteById(anyString());

        // Act
        productIndexingService.deleteFromIndex("prod-1");

        // Assert
        verify(searchRepository).deleteById("prod-1");
    }

    @Test
    @DisplayName("Delete From Index - Should throw exception when deletion fails")
    void deleteFromIndex_WhenDeletionFails_ShouldThrowException() {
        // Arrange
        doThrow(new RuntimeException("Elasticsearch delete failed"))
                .when(searchRepository).deleteById(anyString());

        // Act & Assert
        assertThrows(RuntimeException.class, () -> {
            productIndexingService.deleteFromIndex("prod-1");
        });

        verify(searchRepository).deleteById("prod-1");
    }

    @Test
    @DisplayName("Reindex All - Should reindex all products from MongoDB")
    void reindexAll_WithProductsInMongoDB_ShouldReindexSuccessfully() {
        // Arrange
        Product product1 = new Product();
        product1.setId("prod-1");
        product1.setName("Product 1");
        product1.setPrice(new BigDecimal("100.00"));
        product1.setCategory("Electronics");

        Product product2 = new Product();
        product2.setId("prod-2");
        product2.setName("Product 2");
        product2.setPrice(new BigDecimal("200.00"));
        product2.setCategory("Books");

        List<Product> products = Arrays.asList(product1, product2);

        when(productRepository.findAll()).thenReturn(products);
        doNothing().when(searchRepository).deleteAll();
        when(searchRepository.saveAll(anyIterable())).thenReturn(Arrays.asList());

        // Act
        long count = productIndexingService.reindexAll();

        // Assert
        assertEquals(2, count);
        verify(searchRepository).deleteAll();
        verify(productRepository).findAll();
        verify(searchRepository).saveAll(anyIterable());
    }

    @Test
    @DisplayName("Reindex All - Should return 0 when no products exist")
    void reindexAll_WithNoProducts_ShouldReturn0() {
        // Arrange
        when(productRepository.findAll()).thenReturn(Arrays.asList());
        doNothing().when(searchRepository).deleteAll();
        when(searchRepository.saveAll(anyIterable())).thenReturn(Arrays.asList());

        // Act
        long count = productIndexingService.reindexAll();

        // Assert
        assertEquals(0, count);
        verify(searchRepository).deleteAll();
        verify(productRepository).findAll();
    }

    @Test
    @DisplayName("Reindex All - Should throw exception when reindexing fails")
    void reindexAll_WhenReindexingFails_ShouldThrowException() {
        // Arrange
        when(productRepository.findAll()).thenThrow(new RuntimeException("MongoDB connection failed"));

        // Act & Assert
        assertThrows(RuntimeException.class, () -> {
            productIndexingService.reindexAll();
        });

        verify(searchRepository).deleteAll();
        verify(productRepository).findAll();
    }

    @Test
    @DisplayName("Reindex In Batches - Should reindex products in specified batch size")
    void reindexInBatches_WithBatchSize_ShouldReindexInBatches() {
        // Arrange
        Product product1 = new Product();
        product1.setId("prod-1");
        product1.setName("Product 1");
        product1.setPrice(new BigDecimal("100.00"));

        Product product2 = new Product();
        product2.setId("prod-2");
        product2.setName("Product 2");
        product2.setPrice(new BigDecimal("200.00"));

        Product product3 = new Product();
        product3.setId("prod-3");
        product3.setName("Product 3");
        product3.setPrice(new BigDecimal("300.00"));

        List<Product> products = Arrays.asList(product1, product2, product3);

        when(productRepository.findAll()).thenReturn(products);
        doNothing().when(searchRepository).deleteAll();
        when(searchRepository.saveAll(anyIterable())).thenReturn(Arrays.asList());

        // Act
        long count = productIndexingService.reindexInBatches(2);

        // Assert
        assertEquals(3, count);
        verify(searchRepository).deleteAll();
        verify(productRepository).findAll();
        verify(searchRepository, atLeastOnce()).saveAll(anyIterable());
    }

    @Test
    @DisplayName("Reindex In Batches - Should handle single batch")
    void reindexInBatches_WithSingleBatch_ShouldReindexSuccessfully() {
        // Arrange
        Product product1 = new Product();
        product1.setId("prod-1");
        product1.setName("Product 1");

        List<Product> products = Arrays.asList(product1);

        when(productRepository.findAll()).thenReturn(products);
        doNothing().when(searchRepository).deleteAll();
        when(searchRepository.saveAll(anyIterable())).thenReturn(Arrays.asList());

        // Act
        long count = productIndexingService.reindexInBatches(10);

        // Assert
        assertEquals(1, count);
        verify(searchRepository).deleteAll();
        verify(productRepository).findAll();
        verify(searchRepository).saveAll(anyIterable());
    }

    @Test
    @DisplayName("Reindex In Batches - Should throw exception when batch reindexing fails")
    void reindexInBatches_WhenReindexingFails_ShouldThrowException() {
        // Arrange
        doThrow(new RuntimeException("Failed to clear index"))
                .when(searchRepository).deleteAll();

        // Act & Assert
        assertThrows(RuntimeException.class, () -> {
            productIndexingService.reindexInBatches(100);
        });

        verify(searchRepository).deleteAll();
    }

    @Test
    @DisplayName("Is Indexed - Should return true when product exists in index")
    void isIndexed_WhenProductExists_ShouldReturnTrue() {
        // Arrange
        when(searchRepository.existsById("prod-1")).thenReturn(true);

        // Act
        boolean isIndexed = productIndexingService.isIndexed("prod-1");

        // Assert
        assertTrue(isIndexed);
        verify(searchRepository).existsById("prod-1");
    }

    @Test
    @DisplayName("Is Indexed - Should return false when product does not exist")
    void isIndexed_WhenProductDoesNotExist_ShouldReturnFalse() {
        // Arrange
        when(searchRepository.existsById("prod-999")).thenReturn(false);

        // Act
        boolean isIndexed = productIndexingService.isIndexed("prod-999");

        // Assert
        assertFalse(isIndexed);
        verify(searchRepository).existsById("prod-999");
    }

    @Test
    @DisplayName("Get Indexed Count - Should return count of indexed products")
    void getIndexedCount_ShouldReturnCount() {
        // Arrange
        when(searchRepository.count()).thenReturn(42L);

        // Act
        long count = productIndexingService.getIndexedCount();

        // Assert
        assertEquals(42L, count);
        verify(searchRepository).count();
    }

    @Test
    @DisplayName("Get Indexed Count - Should return 0 when index is empty")
    void getIndexedCount_WhenIndexEmpty_ShouldReturn0() {
        // Arrange
        when(searchRepository.count()).thenReturn(0L);

        // Act
        long count = productIndexingService.getIndexedCount();

        // Assert
        assertEquals(0L, count);
        verify(searchRepository).count();
    }

    @Test
    @DisplayName("Reindex On Startup - Should reindex when Elasticsearch is empty")
    void reindexOnStartup_WhenElasticsearchEmpty_ShouldReindex() {
        // Arrange
        when(productRepository.count()).thenReturn(10L);
        when(searchRepository.count()).thenReturn(0L);
        when(productRepository.findAll()).thenReturn(Arrays.asList(testProduct));
        doNothing().when(searchRepository).deleteAll();
        when(searchRepository.saveAll(anyIterable())).thenReturn(Arrays.asList());

        // Act
        productIndexingService.reindexOnStartup();

        // Assert
        verify(productRepository).count();
        verify(searchRepository, atLeast(1)).count();
        verify(productRepository).findAll();
    }

    @Test
    @DisplayName("Reindex On Startup - Should skip when counts match")
    void reindexOnStartup_WhenCountsMatch_ShouldSkipReindex() {
        // Arrange
        when(productRepository.count()).thenReturn(10L);
        when(searchRepository.count()).thenReturn(10L);

        // Act
        productIndexingService.reindexOnStartup();

        // Assert
        verify(productRepository).count();
        verify(searchRepository).count();
        verify(productRepository, never()).findAll();
    }

    @Test
    @DisplayName("Reindex On Startup - Should not throw when Elasticsearch is unavailable")
    void reindexOnStartup_WhenElasticsearchUnavailable_ShouldNotThrow() {
        // Arrange
        when(productRepository.count()).thenThrow(new RuntimeException("Database unavailable"));

        // Act & Assert - Should not throw exception
        assertDoesNotThrow(() -> {
            productIndexingService.reindexOnStartup();
        });
    }

    @Test
    @DisplayName("Reindex On Startup - Should warn when counts mismatch")
    void reindexOnStartup_WhenCountsMismatch_ShouldWarn() {
        // Arrange
        when(productRepository.count()).thenReturn(100L);
        when(searchRepository.count()).thenReturn(95L);

        // Act
        productIndexingService.reindexOnStartup();

        // Assert
        verify(productRepository).count();
        verify(searchRepository).count();
        verify(productRepository, never()).findAll(); // Should not auto-reindex, just warn
    }
}
