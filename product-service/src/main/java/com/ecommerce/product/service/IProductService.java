package com.ecommerce.product.service;

import com.ecommerce.product.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Product Service interface for better abstraction and testability.
 * Defines all product management operations.
 */
public interface IProductService {

    /**
     * Get all products with pagination
     */
    Page<Product> getAllProducts(Pageable pageable);

    /**
     * Get product by ID
     */
    Optional<Product> getProductById(String id);

    /**
     * Get products by category
     */
    List<Product> getProductsByCategory(String category);

    /**
     * Get products by category with pagination
     */
    Page<Product> getProductsByCategoryPaged(String category, Pageable pageable);

    /**
     * Search products by name
     */
    List<Product> searchProducts(String name);

    /**
     * Search products by name with pagination
     */
    Page<Product> searchProductsPaged(String name, Pageable pageable);

    /**
     * Get available products (stock > 0)
     */
    List<Product> getAvailableProducts();

    /**
     * Get available products with pagination
     */
    Page<Product> getAvailableProductsPaged(Pageable pageable);

    /**
     * Create a new product
     */
    Product createProduct(Product product);

    /**
     * Update existing product
     */
    Product updateProduct(String id, Product productDetails);

    /**
     * Delete product by ID
     */
    void deleteProduct(String id);

    /**
     * Update stock quantity for a product
     */
    boolean updateStock(String productId, Integer quantity);

    /**
     * Bulk update stock for multiple products
     * @param updates List of stock update requests
     * @return Map of productId to success/failure
     */
    Map<String, Boolean> bulkUpdateStock(List<com.ecommerce.product.dto.StockUpdateRequest> updates);
}
