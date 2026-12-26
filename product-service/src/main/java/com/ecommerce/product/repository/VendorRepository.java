package com.ecommerce.product.repository;

import com.ecommerce.product.entity.Vendor;
import com.ecommerce.product.entity.VendorStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for managing vendors/suppliers.
 */
@Repository
public interface VendorRepository extends MongoRepository<Vendor, String> {

    /**
     * Find vendor by name.
     *
     * @param name Vendor name
     * @return Optional vendor
     */
    Optional<Vendor> findByName(String name);

    /**
     * Find vendor by email.
     *
     * @param email Vendor email
     * @return Optional vendor
     */
    Optional<Vendor> findByEmail(String email);

    /**
     * Find all vendors by status.
     *
     * @param status Vendor status
     * @param pageable Pagination
     * @return Page of vendors
     */
    Page<Vendor> findByStatus(VendorStatus status, Pageable pageable);

    /**
     * Find all active vendors.
     *
     * @return List of active vendors
     */
    List<Vendor> findByStatus(VendorStatus status);

    /**
     * Count vendors by status.
     *
     * @param status Vendor status
     * @return Count of vendors
     */
    long countByStatus(VendorStatus status);
}
