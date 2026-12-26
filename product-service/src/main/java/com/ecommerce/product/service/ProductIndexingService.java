package com.ecommerce.product.service;

import com.ecommerce.product.entity.Product;
import com.ecommerce.product.entity.ProductSearchDocument;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.repository.ProductSearchRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for indexing products into Elasticsearch.
 *
 * Handles synchronization between MongoDB (source of truth)
 * and Elasticsearch (search index) for product data.
 */
@Service
public class ProductIndexingService {

    private static final Logger logger = LoggerFactory.getLogger(ProductIndexingService.class);

    private final ProductRepository productRepository;
    private final ProductSearchRepository searchRepository;

    public ProductIndexingService(ProductRepository productRepository,
                                   ProductSearchRepository searchRepository) {
        this.productRepository = productRepository;
        this.searchRepository = searchRepository;
    }

    /**
     * Index a single product into Elasticsearch.
     *
     * @param product Product to index
     */
    public void indexProduct(Product product) {
        try {
            ProductSearchDocument searchDoc = ProductSearchDocument.fromProduct(product);
            searchRepository.save(searchDoc);
            logger.info("Indexed product: {} (ID: {})", product.getName(), product.getId());
        } catch (Exception e) {
            logger.error("Failed to index product: {} (ID: {})", product.getName(), product.getId(), e);
            throw new RuntimeException("Failed to index product", e);
        }
    }

    /**
     * Update a product in the Elasticsearch index.
     *
     * @param product Product to update
     */
    public void updateIndex(Product product) {
        indexProduct(product); // ElasticsearchRepository.save handles both insert and update
    }

    /**
     * Remove a product from the Elasticsearch index.
     *
     * @param productId ID of product to remove
     */
    public void deleteFromIndex(String productId) {
        try {
            searchRepository.deleteById(productId);
            logger.info("Deleted product from index: {}", productId);
        } catch (Exception e) {
            logger.error("Failed to delete product from index: {}", productId, e);
            throw new RuntimeException("Failed to delete product from index", e);
        }
    }

    /**
     * Reindex all products from MongoDB to Elasticsearch.
     *
     * This is a bulk operation that should be used for:
     * - Initial data population
     * - Recovery from index corruption
     * - After schema changes
     *
     * @return Number of products indexed
     */
    public long reindexAll() {
        logger.info("Starting full reindex of all products...");

        try {
            // Clear existing index
            searchRepository.deleteAll();
            logger.info("Cleared existing Elasticsearch index");

            // Fetch all products from MongoDB
            List<Product> products = productRepository.findAll();
            logger.info("Found {} products in MongoDB", products.size());

            // Convert to search documents
            List<ProductSearchDocument> searchDocs = products.stream()
                    .map(ProductSearchDocument::fromProduct)
                    .collect(Collectors.toList());

            // Bulk save to Elasticsearch
            searchRepository.saveAll(searchDocs);
            logger.info("Successfully reindexed {} products", searchDocs.size());

            return searchDocs.size();
        } catch (Exception e) {
            logger.error("Failed to reindex all products", e);
            throw new RuntimeException("Failed to reindex products", e);
        }
    }

    /**
     * Reindex products in batches for better performance.
     *
     * @param batchSize Number of products per batch
     * @return Total number of products indexed
     */
    public long reindexInBatches(int batchSize) {
        logger.info("Starting batch reindex with batch size: {}", batchSize);

        try {
            // Clear existing index
            searchRepository.deleteAll();

            List<Product> products = productRepository.findAll();
            long totalIndexed = 0;

            for (int i = 0; i < products.size(); i += batchSize) {
                int endIndex = Math.min(i + batchSize, products.size());
                List<Product> batch = products.subList(i, endIndex);

                List<ProductSearchDocument> searchDocs = batch.stream()
                        .map(ProductSearchDocument::fromProduct)
                        .collect(Collectors.toList());

                searchRepository.saveAll(searchDocs);
                totalIndexed += searchDocs.size();

                logger.info("Indexed batch {}-{} ({} products)", i, endIndex, searchDocs.size());
            }

            logger.info("Batch reindex complete. Total products indexed: {}", totalIndexed);
            return totalIndexed;
        } catch (Exception e) {
            logger.error("Failed to reindex products in batches", e);
            throw new RuntimeException("Failed to reindex products", e);
        }
    }

    /**
     * Check if a product exists in the search index.
     *
     * @param productId Product ID to check
     * @return true if product exists in index
     */
    public boolean isIndexed(String productId) {
        return searchRepository.existsById(productId);
    }

    /**
     * Get the total count of indexed products.
     *
     * @return Number of products in Elasticsearch index
     */
    public long getIndexedCount() {
        return searchRepository.count();
    }

    /**
     * Automatically reindex all products on application startup.
     * This ensures the search index is always in sync.
     *
     * Note: In production, this should be done via a scheduled job
     * or triggered manually to avoid startup delays.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void reindexOnStartup() {
        try {
            logger.info("Application ready - checking Elasticsearch index...");

            long mongoCount = productRepository.count();
            long esCount = searchRepository.count();

            logger.info("MongoDB products: {}, Elasticsearch products: {}", mongoCount, esCount);

            // Only reindex if there's a mismatch (or ES is empty)
            if (esCount == 0 && mongoCount > 0) {
                logger.info("Elasticsearch index is empty. Performing initial reindex...");
                reindexInBatches(100);
            } else if (esCount != mongoCount) {
                logger.warn("Product count mismatch detected. Consider running manual reindex.");
            } else {
                logger.info("Elasticsearch index is in sync with MongoDB");
            }
        } catch (Exception e) {
            logger.error("Failed to check/reindex on startup. Search functionality may be impaired.", e);
            // Don't throw - allow application to start even if Elasticsearch is unavailable
        }
    }
}
