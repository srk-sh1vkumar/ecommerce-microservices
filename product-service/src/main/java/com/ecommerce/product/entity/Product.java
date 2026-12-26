package com.ecommerce.product.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.TextIndexed;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Document(collection = "products")
@CompoundIndexes({
    @CompoundIndex(name = "category_price_idx", def = "{'category': 1, 'price': 1}"),
    @CompoundIndex(name = "category_stock_idx", def = "{'category': 1, 'stockQuantity': 1}"),
    @CompoundIndex(name = "category_created_idx", def = "{'category': 1, 'createdAt': -1}")
})
public class Product {
    @Id
    private String id;

    @NotBlank(message = "Product name is required")
    @Size(min = 3, max = 100, message = "Product name must be between 3 and 100 characters")
    @TextIndexed
    private String name;

    @NotBlank(message = "Product description is required")
    @Size(min = 10, max = 500, message = "Description must be between 10 and 500 characters")
    @TextIndexed
    private String description;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.01", message = "Price must be greater than 0")
    @DecimalMax(value = "999999.99", message = "Price is too high")
    private BigDecimal price;

    @NotBlank(message = "Category is required")
    @Pattern(regexp = "^(Electronics|Clothing|Books|Home|Toys|Sports|Beauty|Food)$",
             message = "Invalid category. Must be one of: Electronics, Clothing, Books, Home, Toys, Sports, Beauty, Food")
    @Indexed
    private String category;

    @NotNull(message = "Stock quantity is required")
    @Min(value = 0, message = "Stock quantity cannot be negative")
    @Max(value = 10000, message = "Stock quantity is too high")
    private Integer stockQuantity;

    @Pattern(regexp = "^(https?://.*|)$", message = "Image URL must be a valid HTTP/HTTPS URL or empty")
    private String imageUrl;

    @Indexed
    private LocalDateTime createdAt = LocalDateTime.now();

    // Review aggregation fields
    private Double averageRating = 0.0;

    private Integer reviewCount = 0;

    // Brand field for filtering
    @TextIndexed
    private String brand;

    // Inventory Management fields
    private String vendorId; // Reference to Vendor

    private Integer reorderPoint; // Minimum stock level before reordering

    private Integer reorderQuantity; // Quantity to order when restocking

    private Integer reservedQuantity; // Stock reserved for pending orders

    private LocalDateTime lastRestockedAt;

    public Product() {
        this.reservedQuantity = 0;
        this.reorderPoint = 10; // Default reorder point
        this.reorderQuantity = 50; // Default reorder quantity
    }
    
    public Product(String name, String description, BigDecimal price, String category, Integer stockQuantity, String imageUrl) {
        this.name = name;
        this.description = description;
        this.price = price;
        this.category = category;
        this.stockQuantity = stockQuantity;
        this.imageUrl = imageUrl;
    }
    
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    
    public Integer getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(Integer stockQuantity) { this.stockQuantity = stockQuantity; }
    
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public Double getAverageRating() { return averageRating; }
    public void setAverageRating(Double averageRating) { this.averageRating = averageRating; }

    public Integer getReviewCount() { return reviewCount; }
    public void setReviewCount(Integer reviewCount) { this.reviewCount = reviewCount; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getVendorId() { return vendorId; }
    public void setVendorId(String vendorId) { this.vendorId = vendorId; }

    public Integer getReorderPoint() { return reorderPoint; }
    public void setReorderPoint(Integer reorderPoint) { this.reorderPoint = reorderPoint; }

    public Integer getReorderQuantity() { return reorderQuantity; }
    public void setReorderQuantity(Integer reorderQuantity) { this.reorderQuantity = reorderQuantity; }

    public Integer getReservedQuantity() { return reservedQuantity; }
    public void setReservedQuantity(Integer reservedQuantity) { this.reservedQuantity = reservedQuantity; }

    public LocalDateTime getLastRestockedAt() { return lastRestockedAt; }
    public void setLastRestockedAt(LocalDateTime lastRestockedAt) { this.lastRestockedAt = lastRestockedAt; }

    /**
     * Get available stock (total stock minus reserved).
     */
    public Integer getAvailableQuantity() {
        return stockQuantity - (reservedQuantity != null ? reservedQuantity : 0);
    }

    /**
     * Check if stock is low (at or below reorder point).
     */
    public boolean isLowStock() {
        return stockQuantity != null && reorderPoint != null && stockQuantity <= reorderPoint;
    }

    /**
     * Check if product is out of stock.
     */
    public boolean isOutOfStock() {
        return stockQuantity == null || stockQuantity == 0;
    }
}