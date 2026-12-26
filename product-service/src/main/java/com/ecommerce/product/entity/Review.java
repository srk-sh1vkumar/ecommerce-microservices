package com.ecommerce.product.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;

import java.time.LocalDateTime;

/**
 * Entity representing a product review.
 * Supports verified purchase validation, ratings, and moderation.
 */
@Document(collection = "reviews")
@CompoundIndexes({
    @CompoundIndex(name = "product_created_idx", def = "{'productId': 1, 'createdAt': -1}"),
    @CompoundIndex(name = "user_product_idx", def = "{'userEmail': 1, 'productId': 1}", unique = true)
})
public class Review {

    @Id
    private String id;

    @Indexed
    private String productId;

    @Indexed
    private String userEmail;

    private String userName;

    private int rating; // 1-5 stars

    private String title;

    private String comment;

    private boolean verifiedPurchase;

    @Indexed
    private ReviewStatus status; // PENDING, APPROVED, REJECTED

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private int helpfulCount; // Number of users who found this review helpful

    private int notHelpfulCount;

    // Moderation fields
    private String moderatorEmail;

    private String moderationNotes;

    private LocalDateTime moderatedAt;

    public Review() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        this.status = ReviewStatus.PENDING;
        this.helpfulCount = 0;
        this.notHelpfulCount = 0;
    }

    public Review(String productId, String userEmail, String userName, int rating, String title, String comment) {
        this();
        this.productId = productId;
        this.userEmail = userEmail;
        this.userName = userName;
        this.rating = rating;
        this.title = title;
        this.comment = comment;
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public int getRating() {
        return rating;
    }

    public void setRating(int rating) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }
        this.rating = rating;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public boolean isVerifiedPurchase() {
        return verifiedPurchase;
    }

    public void setVerifiedPurchase(boolean verifiedPurchase) {
        this.verifiedPurchase = verifiedPurchase;
    }

    public ReviewStatus getStatus() {
        return status;
    }

    public void setStatus(ReviewStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public int getHelpfulCount() {
        return helpfulCount;
    }

    public void setHelpfulCount(int helpfulCount) {
        this.helpfulCount = helpfulCount;
    }

    public int getNotHelpfulCount() {
        return notHelpfulCount;
    }

    public void setNotHelpfulCount(int notHelpfulCount) {
        this.notHelpfulCount = notHelpfulCount;
    }

    public String getModeratorEmail() {
        return moderatorEmail;
    }

    public void setModeratorEmail(String moderatorEmail) {
        this.moderatorEmail = moderatorEmail;
    }

    public String getModerationNotes() {
        return moderationNotes;
    }

    public void setModerationNotes(String moderationNotes) {
        this.moderationNotes = moderationNotes;
    }

    public LocalDateTime getModeratedAt() {
        return moderatedAt;
    }

    public void setModeratedAt(LocalDateTime moderatedAt) {
        this.moderatedAt = moderatedAt;
    }

    /**
     * Mark review as helpful.
     */
    public void markHelpful() {
        this.helpfulCount++;
    }

    /**
     * Mark review as not helpful.
     */
    public void markNotHelpful() {
        this.notHelpfulCount++;
    }

    /**
     * Approve the review.
     */
    public void approve(String moderatorEmail) {
        this.status = ReviewStatus.APPROVED;
        this.moderatorEmail = moderatorEmail;
        this.moderatedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Reject the review.
     */
    public void reject(String moderatorEmail, String notes) {
        this.status = ReviewStatus.REJECTED;
        this.moderatorEmail = moderatorEmail;
        this.moderationNotes = notes;
        this.moderatedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }
}
