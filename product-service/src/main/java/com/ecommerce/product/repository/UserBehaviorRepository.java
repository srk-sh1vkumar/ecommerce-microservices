package com.ecommerce.product.repository;

import com.ecommerce.product.entity.ActionType;
import com.ecommerce.product.entity.UserBehavior;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for user behavior tracking.
 * Supports queries for recommendation generation.
 */
@Repository
public interface UserBehaviorRepository extends MongoRepository<UserBehavior, String> {

    /**
     * Find recent behaviors for a user (for personalized recommendations).
     */
    List<UserBehavior> findByUserEmailOrderByTimestampDesc(String userEmail);

    /**
     * Find user behaviors within a time window.
     */
    List<UserBehavior> findByUserEmailAndTimestampAfterOrderByTimestampDesc(
            String userEmail, LocalDateTime since);

    /**
     * Find all users who interacted with a product (for collaborative filtering).
     */
    List<UserBehavior> findByProductId(String productId);

    /**
     * Find frequently bought together products.
     * Returns products that were purchased (ACTION_TYPE = PURCHASE) in same session.
     */
    @Query("{ 'productId': ?0, 'actionType': 'PURCHASE' }")
    List<UserBehavior> findPurchasesForProduct(String productId);

    /**
     * Find all behaviors for a specific action type.
     */
    List<UserBehavior> findByActionType(ActionType actionType);

    /**
     * Find trending products based on recent views.
     */
    @Query("{ 'actionType': 'VIEW', 'timestamp': { $gte: ?0 } }")
    List<UserBehavior> findRecentViews(LocalDateTime since);

    /**
     * Clean up old behavior data.
     */
    void deleteByTimestampBefore(LocalDateTime before);
}
