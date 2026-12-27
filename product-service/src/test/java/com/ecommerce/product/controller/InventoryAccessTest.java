package com.ecommerce.product.controller;

import com.ecommerce.common.security.MethodSecurityConfig;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.repository.VendorRepository;
import com.ecommerce.product.service.InventoryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Checks who may complete the stock step of a paid order. */
@SpringJUnitConfig({InventoryController.class, MethodSecurityConfig.class})
class InventoryAccessTest {

    @Autowired
    private InventoryController controller;

    @MockBean
    private InventoryService inventoryService;

    @MockBean
    private VendorRepository vendorRepository;

    @Test
    @WithMockUser(roles = "SERVICE")
    @DisplayName("Another service can fulfil an order")
    void serviceCanFulfil() {
        Product product = new Product();
        product.setId("p1");
        product.setStockQuantity(8);
        product.setReservedQuantity(0);
        when(inventoryService.fulfillOrder("p1", 2, "o1")).thenReturn(product);

        assertThat(controller.fulfillOrder("p1", request()).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("A customer cannot fulfil an order")
    void customerCannotFulfil() {
        assertThatThrownBy(() -> controller.fulfillOrder("p1", request()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(inventoryService);
    }

    private static InventoryController.ReservationRequest request() {
        InventoryController.ReservationRequest request = new InventoryController.ReservationRequest();
        request.setQuantity(2);
        request.setOrderId("o1");
        return request;
    }
}
