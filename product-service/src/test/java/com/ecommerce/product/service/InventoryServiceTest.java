package com.ecommerce.product.service;

import com.ecommerce.product.entity.Product;
import com.ecommerce.product.repository.InventoryAdjustmentRepository;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.repository.VendorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@DisplayName("InventoryService stock reservation")
class InventoryServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private VendorRepository vendorRepository;

    @Mock
    private InventoryAdjustmentRepository adjustmentRepository;

    @InjectMocks
    private InventoryService inventoryService;

    /** What the database holds. Like MongoDB, each read returns a separate object. */
    private Product stored;

    @BeforeEach
    void setUp() {
        stored = product(100, 0);
        lenient().when(productRepository.findById("prod1"))
                .thenAnswer(i -> Optional.of(product(stored.getStockQuantity(), stored.getReservedQuantity())));
        lenient().when(productRepository.save(any(Product.class))).thenAnswer(i -> {
            Product saved = i.getArgument(0);
            stored = product(saved.getStockQuantity(), saved.getReservedQuantity());
            return saved;
        });
    }

    @Test
    @DisplayName("Fulfilling an order reduces both stock and the reservation")
    void fulfillOrder_reducesStockAndReservation() {
        inventoryService.reserveStock("prod1", 5, "order1");
        inventoryService.fulfillOrder("prod1", 5, "order1");

        assertThat(stored.getStockQuantity()).isEqualTo(95);
        assertThat(stored.getReservedQuantity()).isZero();
        assertThat(stored.getAvailableQuantity()).isEqualTo(95);
    }

    @Test
    @DisplayName("A failed fulfilment changes nothing")
    void fulfillOrder_withTooLittleStock_changesNothing() {
        stored = product(3, 3);

        assertThatThrownBy(() -> inventoryService.fulfillOrder("prod1", 5, "order1"))
                .isInstanceOf(IllegalStateException.class);

        assertThat(stored.getStockQuantity()).isEqualTo(3);
        assertThat(stored.getReservedQuantity()).isEqualTo(3);
    }

    @Test
    @DisplayName("Releasing a reservation makes the stock available again")
    void releaseStock_restoresAvailability() {
        inventoryService.reserveStock("prod1", 5, "order1");
        assertThat(stored.getAvailableQuantity()).isEqualTo(95);

        inventoryService.releaseStock("prod1", 5, "order1");

        assertThat(stored.getAvailableQuantity()).isEqualTo(100);
    }

    @Test
    @DisplayName("Reserving more than is available is refused")
    void reserveStock_beyondAvailable_isRefused() {
        stored = product(10, 8);

        assertThatThrownBy(() -> inventoryService.reserveStock("prod1", 3, "order1"))
                .isInstanceOf(IllegalStateException.class);

        assertThat(stored.getReservedQuantity()).isEqualTo(8);
    }

    private static Product product(int stock, int reserved) {
        Product product = new Product();
        product.setId("prod1");
        product.setName("Product 1");
        product.setStockQuantity(stock);
        product.setReservedQuantity(reserved);
        return product;
    }
}
