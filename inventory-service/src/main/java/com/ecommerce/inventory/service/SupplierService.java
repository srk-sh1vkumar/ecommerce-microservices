package com.ecommerce.inventory.service;

import com.ecommerce.inventory.dto.SupplierRequest;
import com.ecommerce.inventory.entity.Supplier;
import com.ecommerce.inventory.entity.SupplierStatus;
import com.ecommerce.inventory.repository.SupplierRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service for managing suppliers
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SupplierService {

    private final SupplierRepository supplierRepository;

    /**
     * Create new supplier
     */
    @Transactional
    public Supplier createSupplier(SupplierRequest request) {
        Supplier supplier = new Supplier();
        supplier.setName(request.getName());
        supplier.setContactEmail(request.getContactEmail());
        supplier.setContactPhone(request.getContactPhone());
        supplier.setLeadTimeDays(request.getLeadTimeDays());
        supplier.setMinimumOrderQuantity(request.getMinimumOrderQuantity());
        supplier.setReliabilityScore(request.getReliabilityScore() != null ? request.getReliabilityScore() : 1.0);
        supplier.setPreferred(request.getPreferred() != null ? request.getPreferred() : false);
        supplier.setStatus(SupplierStatus.ACTIVE);
        supplier.setCreatedAt(LocalDateTime.now());

        supplier = supplierRepository.save(supplier);

        log.info("Created new supplier: {} ({})", supplier.getName(), supplier.getId());

        return supplier;
    }

    /**
     * Update existing supplier
     */
    @Transactional
    public Supplier updateSupplier(String supplierId, SupplierRequest request) {
        Supplier supplier = supplierRepository.findById(supplierId)
            .orElseThrow(() -> new RuntimeException("Supplier not found: " + supplierId));

        supplier.setName(request.getName());
        supplier.setContactEmail(request.getContactEmail());
        supplier.setContactPhone(request.getContactPhone());
        supplier.setLeadTimeDays(request.getLeadTimeDays());
        supplier.setMinimumOrderQuantity(request.getMinimumOrderQuantity());
        if (request.getReliabilityScore() != null) {
            supplier.setReliabilityScore(request.getReliabilityScore());
        }
        if (request.getPreferred() != null) {
            supplier.setPreferred(request.getPreferred());
        }

        supplier = supplierRepository.save(supplier);

        log.info("Updated supplier: {}", supplier.getId());

        return supplier;
    }

    /**
     * Get all suppliers
     */
    public List<Supplier> getAllSuppliers() {
        return supplierRepository.findAll();
    }

    /**
     * Get preferred suppliers
     */
    public List<Supplier> getPreferredSuppliers() {
        return supplierRepository.findByPreferredTrue();
    }

    /**
     * Get supplier by ID
     */
    public Supplier getSupplier(String supplierId) {
        return supplierRepository.findById(supplierId)
            .orElseThrow(() -> new RuntimeException("Supplier not found: " + supplierId));
    }

    /**
     * Deactivate supplier
     */
    @Transactional
    public void deactivateSupplier(String supplierId) {
        Supplier supplier = getSupplier(supplierId);
        supplier.setStatus(SupplierStatus.INACTIVE);
        supplierRepository.save(supplier);

        log.info("Deactivated supplier: {}", supplierId);
    }
}
