package com.ecommerce.order.repository;

import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.entity.OrderStatusHistory;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for managing order status history.
 */
@Repository
public interface OrderStatusHistoryRepository extends MongoRepository<OrderStatusHistory, String> {

    /**
     * Find all status changes for a given order, sorted by timestamp (newest first).
     *
     * @param orderId Order ID
     * @return List of status history entries
     */
    List<OrderStatusHistory> findByOrderIdOrderByTimestampDesc(String orderId);

    /**
     * Find all status changes for a given order, sorted by timestamp (oldest first).
     *
     * @param orderId Order ID
     * @return List of status history entries
     */
    List<OrderStatusHistory> findByOrderIdOrderByTimestampAsc(String orderId);

    /**
     * Find all status changes for a specific status.
     *
     * @param status Order status
     * @return List of status history entries
     */
    List<OrderStatusHistory> findByStatus(OrderStatus status);

    /**
     * Find all status changes within a date range.
     *
     * @param startDate Start date
     * @param endDate End date
     * @return List of status history entries
     */
    List<OrderStatusHistory> findByTimestampBetween(LocalDateTime startDate, LocalDateTime endDate);

    /**
     * Find the most recent status change for an order.
     *
     * @param orderId Order ID
     * @return Most recent status history entry
     */
    OrderStatusHistory findFirstByOrderIdOrderByTimestampDesc(String orderId);

    /**
     * Count status changes for an order.
     *
     * @param orderId Order ID
     * @return Count of status changes
     */
    long countByOrderId(String orderId);

    /**
     * Delete all history for an order (for admin purposes).
     *
     * @param orderId Order ID
     */
    void deleteByOrderId(String orderId);
}
