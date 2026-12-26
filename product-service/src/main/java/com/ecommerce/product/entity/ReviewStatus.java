package com.ecommerce.product.entity;

/**
 * Status of a product review in the moderation workflow.
 */
public enum ReviewStatus {
    /**
     * Review submitted but not yet moderated.
     */
    PENDING,

    /**
     * Review approved by moderator and visible to public.
     */
    APPROVED,

    /**
     * Review rejected by moderator (spam, inappropriate content, etc.).
     */
    REJECTED
}
