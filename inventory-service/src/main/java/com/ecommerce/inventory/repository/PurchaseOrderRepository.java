package com.ecommerce.inventory.repository;

import com.ecommerce.inventory.entity.OrderStatus;
import com.ecommerce.inventory.entity.PurchaseOrder;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for PurchaseOrder entity
 */
@Repository
public interface PurchaseOrderRepository extends MongoRepository<PurchaseOrder, String> {

    /**
     * Find purchase order by order number
     */
    Optional<PurchaseOrder> findByOrderNumber(String orderNumber);

    /**
     * Find all purchase orders by supplier
     */
    List<PurchaseOrder> findBySupplierId(String supplierId);

    /**
     * Find all purchase orders by status
     */
    List<PurchaseOrder> findByStatus(OrderStatus status);

    /**
     * Find purchase orders by supplier and status
     */
    List<PurchaseOrder> findBySupplierIdAndStatus(String supplierId, OrderStatus status);

    /**
     * Find overdue purchase orders
     */
    List<PurchaseOrder> findByStatusInAndExpectedDeliveryDateBefore(
            List<OrderStatus> statuses, LocalDateTime date);

    /**
     * Find recent purchase orders
     */
    List<PurchaseOrder> findByCreatedDateAfterOrderByCreatedDateDesc(LocalDateTime date);
}
