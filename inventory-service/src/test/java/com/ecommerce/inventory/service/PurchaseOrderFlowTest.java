package com.ecommerce.inventory.service;

import com.ecommerce.inventory.controller.InventoryController;
import com.ecommerce.inventory.dto.StockReservationRequest;
import com.ecommerce.inventory.entity.*;
import com.ecommerce.inventory.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Runs the real services together, with only the repositories mocked. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Purchase orders, reorders and stock history")
class PurchaseOrderFlowTest {

    private final InventoryItemRepository itemRepository = mock(InventoryItemRepository.class);
    private final InventoryMovementRepository movementRepository = mock(InventoryMovementRepository.class);

    @Mock
    private PurchaseOrderRepository purchaseOrderRepository;
    @Mock
    private SupplierRepository supplierRepository;
    @Spy
    private InventoryItemRepository injectedItemRepository = itemRepository;
    @Spy
    private InventoryService inventoryService = new InventoryService(itemRepository, movementRepository);
    @InjectMocks
    private ReorderService reorderService;

    private InventoryItem item;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        item = new InventoryItem();
        item.setProductId("prod1");
        item.setQuantity(15);
        item.setReservedQuantity(0);
        item.setReorderPoint(20);
        item.setReorderQuantity(50);
        item.setMinimumStock(10);
        item.setMaximumStock(100);
        item.setSupplierId("sup1");
        when(itemRepository.findByProductId("prod1")).thenReturn(Optional.of(item));
        when(itemRepository.save(any(InventoryItem.class))).thenAnswer(i -> i.getArgument(0));
        when(purchaseOrderRepository.save(any(PurchaseOrder.class))).thenAnswer(i -> i.getArgument(0));

        Supplier supplier = new Supplier();
        supplier.setId("sup1");
        supplier.setName("Supplier 1");
        supplier.setLeadTimeDays(5);
        when(supplierRepository.findById("sup1")).thenReturn(Optional.of(supplier));

        mockMvc = MockMvcBuilders.standaloneSetup(
                new InventoryController(inventoryService, reorderService, mock(SupplierService.class))).build();
    }

    @Test
    @DisplayName("Receiving a purchase order adds its items to stock")
    void receive_addsStock() {
        givenPurchaseOrder(OrderStatus.ORDERED, null);

        PurchaseOrder received = reorderService.receivePurchaseOrder("po1");

        assertThat(received.getStatus()).isEqualTo(OrderStatus.RECEIVED);
        assertThat(item.getQuantity()).isEqualTo(55);
        assertThat(item.getLastRestockDate()).isNotNull();
        InventoryMovement movement = savedMovement();
        assertThat(movement.getMovementType()).isEqualTo(MovementType.RESTOCK);
        assertThat(movement.getPreviousStock()).isEqualTo(15);
        assertThat(movement.getNewStock()).isEqualTo(55);
        assertThat(movement.getReferenceId()).isEqualTo("po1");
    }

    @Test
    @DisplayName("A short delivery adds only what arrived")
    void receive_shortDelivery_addsReceivedQuantity() {
        givenPurchaseOrder(OrderStatus.ORDERED, 30);

        reorderService.receivePurchaseOrder("po1");

        assertThat(item.getQuantity()).isEqualTo(45);
    }

    @Test
    @DisplayName("A purchase order cannot be received twice")
    void receive_twice_isRefused() {
        givenPurchaseOrder(OrderStatus.RECEIVED, null);

        assertThatThrownBy(() -> reorderService.receivePurchaseOrder("po1")).hasMessageContaining("RECEIVED");

        assertThat(item.getQuantity()).isEqualTo(15);
    }

    @Test
    @DisplayName("A cancelled purchase order cannot be received")
    void receive_cancelled_isRefused() {
        givenPurchaseOrder(OrderStatus.CANCELLED, null);

        assertThatThrownBy(() -> reorderService.receivePurchaseOrder("po1")).hasMessageContaining("CANCELLED");

        assertThat(item.getQuantity()).isEqualTo(15);
    }

    @Test
    @DisplayName("The reorder endpoint creates a purchase order")
    void reorderEndpoint_createsPurchaseOrder() throws Exception {
        mockMvc.perform(post("/api/inventory/reorder/prod1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.supplierId").value("sup1"))
                .andExpect(jsonPath("$.items[0].productId").value("prod1"))
                .andExpect(jsonPath("$.items[0].quantity").value(85));

        verify(purchaseOrderRepository).save(any(PurchaseOrder.class));
    }

    @Test
    @DisplayName("The reorder endpoint returns 404 for an unknown product")
    void reorderEndpoint_unknownProduct_returns404() throws Exception {
        mockMvc.perform(post("/api/inventory/reorder/missing")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("The reorder endpoint returns 409 when the product has no supplier")
    void reorderEndpoint_withoutSupplier_returns409() throws Exception {
        item.setSupplierId(null);

        mockMvc.perform(post("/api/inventory/reorder/prod1")).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Reserving stock is recorded without a change in stock level")
    void reserve_recordsUnchangedStock() {
        inventoryService.reserveStock(new StockReservationRequest("prod1", 5, "order1", "user1"));

        InventoryMovement movement = savedMovement();
        assertThat(movement.getQuantity()).isEqualTo(5);
        assertThat(movement.getPreviousStock()).isEqualTo(15);
        assertThat(movement.getNewStock()).isEqualTo(15);
    }

    @Test
    @DisplayName("Releasing stock is recorded without a change in stock level")
    void release_recordsUnchangedStock() {
        item.setReservedQuantity(5);

        inventoryService.releaseStock("prod1", 5, "Order cancelled");

        InventoryMovement movement = savedMovement();
        assertThat(movement.getPreviousStock()).isEqualTo(15);
        assertThat(movement.getNewStock()).isEqualTo(15);
    }

    @Test
    @DisplayName("A sale is recorded with the stock level before and after")
    void sale_recordsStockChange() {
        inventoryService.reduceStock("prod1", 5);

        InventoryMovement movement = savedMovement();
        assertThat(movement.getPreviousStock()).isEqualTo(15);
        assertThat(movement.getNewStock()).isEqualTo(10);
    }

    private void givenPurchaseOrder(OrderStatus status, Integer receivedQuantity) {
        PurchaseOrder.OrderItem line = new PurchaseOrder.OrderItem();
        line.setProductId("prod1");
        line.setQuantity(40);
        line.setReceivedQuantity(receivedQuantity);
        PurchaseOrder po = new PurchaseOrder();
        po.setId("po1");
        po.setStatus(status);
        po.setItems(List.of(line));
        when(purchaseOrderRepository.findById("po1")).thenReturn(Optional.of(po));
    }

    private InventoryMovement savedMovement() {
        ArgumentCaptor<InventoryMovement> captor = ArgumentCaptor.forClass(InventoryMovement.class);
        verify(movementRepository).save(captor.capture());
        return captor.getValue();
    }
}
