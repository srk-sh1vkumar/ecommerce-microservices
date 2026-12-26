package com.ecommerce.product.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * Tracks user browsing and interaction behavior for personalized recommendations.
 * Used for real-time recommendation generation based on recent activity.
 */
@Document(collection = "user_behaviors")
@CompoundIndexes({
    @CompoundIndex(name = "user_timestamp_idx", def = "{'userEmail': 1, 'timestamp': -1}"),
    @CompoundIndex(name = "product_action_idx", def = "{'productId': 1, 'actionType': 1}")
})
public class UserBehavior {

    @Id
    private String id;

    private String userEmail;
    private String productId;
    private String productName;
    private String productCategory;
    private ActionType actionType;
    private LocalDateTime timestamp;
    private Integer durationSeconds;  // Time spent viewing product
    private String sessionId;

    public UserBehavior() {
        this.timestamp = LocalDateTime.now();
    }

    public UserBehavior(String userEmail, String productId, ActionType actionType) {
        this.userEmail = userEmail;
        this.productId = productId;
        this.actionType = actionType;
        this.timestamp = LocalDateTime.now();
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getProductCategory() {
        return productCategory;
    }

    public void setProductCategory(String productCategory) {
        this.productCategory = productCategory;
    }

    public ActionType getActionType() {
        return actionType;
    }

    public void setActionType(ActionType actionType) {
        this.actionType = actionType;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public Integer getDurationSeconds() {
        return durationSeconds;
    }

    public void setDurationSeconds(Integer durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }
}
