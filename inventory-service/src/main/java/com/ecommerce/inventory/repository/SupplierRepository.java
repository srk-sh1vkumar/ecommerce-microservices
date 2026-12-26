package com.ecommerce.inventory.repository;

import com.ecommerce.inventory.entity.Supplier;
import com.ecommerce.inventory.entity.SupplierStatus;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for Supplier entity
 */
@Repository
public interface SupplierRepository extends MongoRepository<Supplier, String> {

    /**
     * Find all active suppliers
     */
    List<Supplier> findByStatus(SupplierStatus status);

    /**
     * Find all preferred suppliers
     */
    List<Supplier> findByPreferredTrue();

    /**
     * Find suppliers that can supply a specific product
     */
    List<Supplier> findByProductsSuppliedContaining(String productId);

    /**
     * Find active suppliers for a product, ordered by reliability score
     */
    List<Supplier> findByStatusAndProductsSuppliedContainingOrderByReliabilityScoreDesc(
            SupplierStatus status, String productId);
}
