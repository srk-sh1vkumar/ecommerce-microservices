package com.ecommerce.inventory.service;

import com.ecommerce.inventory.dto.InventoryResponse;
import com.ecommerce.inventory.dto.StockReservationRequest;
import com.ecommerce.inventory.entity.InventoryItem;
import com.ecommerce.inventory.repository.InventoryItemRepository;
import com.ecommerce.inventory.repository.InventoryMovementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for InventoryService
 */
@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private InventoryItemRepository inventoryRepository;

    @Mock
    private InventoryMovementRepository movementRepository;

    @InjectMocks
    private InventoryService inventoryService;

    private InventoryItem testItem;

    @BeforeEach
    void setUp() {
        testItem = new InventoryItem();
        testItem.setProductId("TEST-PRODUCT-1");
        testItem.setQuantity(100);
        testItem.setReservedQuantity(10);
        testItem.setReorderPoint(20);
        testItem.setReorderQuantity(50);
        testItem.setMinimumStock(10);
        testItem.setMaximumStock(500);
        testItem.setLeadTimeDays(7);
    }

    @Test
    void testGetInventory_Success() {
        // Given
        when(inventoryRepository.findByProductId("TEST-PRODUCT-1"))
                .thenReturn(Optional.of(testItem));

        // When
        InventoryResponse response = inventoryService.getInventory("TEST-PRODUCT-1");

        // Then
        assertNotNull(response);
        assertEquals("TEST-PRODUCT-1", response.getProductId());
        assertEquals(100, response.getQuantity());
        assertEquals(10, response.getReservedQuantity());
        assertEquals(90, response.getAvailableQuantity());
        assertEquals("IN_STOCK", response.getStatus());

        verify(inventoryRepository, times(1)).findByProductId("TEST-PRODUCT-1");
    }

    @Test
    void testReserveStock_Success() {
        // Given
        StockReservationRequest request = new StockReservationRequest("TEST-PRODUCT-1", 20, "ORDER-123", "user1");
        when(inventoryRepository.findByProductId("TEST-PRODUCT-1"))
                .thenReturn(Optional.of(testItem));
        when(inventoryRepository.save(any(InventoryItem.class)))
                .thenReturn(testItem);

        // When
        InventoryResponse response = inventoryService.reserveStock(request);

        // Then
        assertNotNull(response);
        assertEquals(30, testItem.getReservedQuantity()); // 10 + 20

        verify(inventoryRepository, times(1)).save(testItem);
        verify(movementRepository, times(1)).save(any());
    }

    @Test
    void testReserveStock_InsufficientStock() {
        // Given
        StockReservationRequest request = new StockReservationRequest("TEST-PRODUCT-1", 100, "ORDER-123", "user1");
        when(inventoryRepository.findByProductId("TEST-PRODUCT-1"))
                .thenReturn(Optional.of(testItem));

        // When & Then
        Exception exception = assertThrows(RuntimeException.class, () -> {
            inventoryService.reserveStock(request);
        });

        assertTrue(exception.getMessage().contains("Insufficient stock"));
        verify(inventoryRepository, never()).save(any());
    }

    @Test
    void testReleaseStock_Success() {
        // Given
        when(inventoryRepository.findByProductId("TEST-PRODUCT-1"))
                .thenReturn(Optional.of(testItem));
        when(inventoryRepository.save(any(InventoryItem.class)))
                .thenReturn(testItem);

        // When
        InventoryResponse response = inventoryService.releaseStock("TEST-PRODUCT-1", 5, "Order cancelled");

        // Then
        assertNotNull(response);
        assertEquals(5, testItem.getReservedQuantity()); // 10 - 5

        verify(inventoryRepository, times(1)).save(testItem);
    }

    @Test
    void testReduceStock_Success() {
        // Given
        when(inventoryRepository.findByProductId("TEST-PRODUCT-1"))
                .thenReturn(Optional.of(testItem));
        when(inventoryRepository.save(any(InventoryItem.class)))
                .thenReturn(testItem);

        // When
        inventoryService.reduceStock("TEST-PRODUCT-1", 10);

        // Then
        assertEquals(90, testItem.getQuantity()); // 100 - 10

        verify(inventoryRepository, times(1)).save(testItem);
    }
}
