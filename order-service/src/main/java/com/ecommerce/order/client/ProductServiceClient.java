package com.ecommerce.order.client;

import com.ecommerce.order.dto.BulkStockUpdateResponse;
import com.ecommerce.order.dto.StockUpdateRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@FeignClient(name = "product-service")
public interface ProductServiceClient {

    @PutMapping("/api/products/{id}/stock")
    Boolean updateStock(@PathVariable("id") String id, @RequestParam("quantity") Integer quantity);

    @PutMapping("/api/products/stock/bulk")
    BulkStockUpdateResponse bulkUpdateStock(@RequestBody List<StockUpdateRequest> updates);

    // Inventory Management endpoints

    /**
     * Reserve stock for a pending order.
     */
    @PostMapping("/api/inventory/{productId}/reserve")
    Map<String, Object> reserveStock(@PathVariable("productId") String productId,
                                      @RequestBody ReservationRequest request);

    /**
     * Release reserved stock (order cancelled).
     */
    @PostMapping("/api/inventory/{productId}/release")
    Map<String, Object> releaseStock(@PathVariable("productId") String productId,
                                      @RequestBody ReservationRequest request);

    /**
     * Fulfill order (reduce stock and reserved quantity).
     * Customers may not do this, so the caller passes a service token.
     */
    @PostMapping("/api/inventory/{productId}/fulfill")
    Map<String, Object> fulfillOrder(@PathVariable("productId") String productId,
                                      @RequestBody ReservationRequest request,
                                      @RequestHeader("Authorization") String authorization);

    /**
     * Request DTO for stock reservations.
     */
    class ReservationRequest {
        private Integer quantity;
        private String orderId;

        public ReservationRequest() {}

        public ReservationRequest(Integer quantity, String orderId) {
            this.quantity = quantity;
            this.orderId = orderId;
        }

        public Integer getQuantity() {
            return quantity;
        }

        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }

        public String getOrderId() {
            return orderId;
        }

        public void setOrderId(String orderId) {
            this.orderId = orderId;
        }
    }
}