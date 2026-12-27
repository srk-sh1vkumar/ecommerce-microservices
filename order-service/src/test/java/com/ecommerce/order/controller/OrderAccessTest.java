package com.ecommerce.order.controller;

import com.ecommerce.common.security.MethodSecurityConfig;
import com.ecommerce.order.dto.CheckoutRequest;
import com.ecommerce.order.dto.StatusUpdateRequest;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.service.IOrderService;
import com.ecommerce.order.service.OrderTrackingService;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Checks who may see, cancel and process an order. */
@SpringJUnitConfig({OrderController.class, OrderTrackingController.class, MethodSecurityConfig.class,
        OrderAccessTest.Config.class})
class OrderAccessTest {

    private static final String OWNER = "ann@example.com";

    @Configuration
    @ComponentScan("com.ecommerce.order.security")
    static class Config {
    }

    @Autowired
    private OrderController orders;

    @Autowired
    private OrderTrackingController tracking;

    @MockBean
    private IOrderService orderService;

    @MockBean
    private OrderTrackingService trackingService;

    @MockBean
    private OrderRepository orderRepository;

    @BeforeEach
    void setUp() {
        when(orderRepository.findById("o1"))
                .thenReturn(Optional.of(new Order(OWNER, BigDecimal.TEN, "1 Test Street")));
    }

    @Test
    @WithMockUser(username = "bob@example.com")
    @DisplayName("Another customer cannot see, place or cancel the order")
    void otherCustomerIsRefused() {
        refused(customerCalls());
        refused(staffCalls());
        verifyNoInteractions(orderService, trackingService);
    }

    @Test
    @WithMockUser(username = OWNER)
    @DisplayName("The owner can see and cancel the order")
    void ownerIsAllowed() {
        allowed(customerCalls());
    }

    @Test
    @WithMockUser(username = OWNER)
    @DisplayName("The owner cannot confirm, ship or deliver the order")
    void ownerCannotProcess() {
        refused(staffCalls());
        verifyNoInteractions(trackingService);
    }

    @Test
    @WithMockUser(username = "manager@example.com", roles = "MANAGER")
    @DisplayName("A manager can do everything")
    void managerIsAllowed() {
        allowed(customerCalls());
        allowed(staffCalls());
    }

    @Test
    @WithMockUser(username = OWNER)
    @DisplayName("A customer gets the same refusal for an order that does not exist")
    void unknownOrderIsRefused() {
        when(orderRepository.findById("none")).thenReturn(Optional.empty());

        refused(List.of(() -> orders.getOrderById("none")));
    }

    private List<ThrowingCallable> customerCalls() {
        CheckoutRequest request = new CheckoutRequest();
        request.setUserEmail(OWNER);
        return List.of(
                () -> orders.checkout(request),
                () -> orders.getOrderHistory(OWNER),
                () -> orders.getOrderById("o1"),
                () -> orders.verifyPurchase(OWNER, "p1"),
                () -> tracking.getOrderTracking("o1"),
                () -> tracking.getOrderTimeline("o1"),
                () -> tracking.getAvailableTransitions("o1"),
                () -> tracking.cancelOrder("o1", "Changed my mind"));
    }

    private List<ThrowingCallable> staffCalls() {
        return List.of(
                () -> tracking.updateOrderStatus("o1", new StatusUpdateRequest()),
                () -> tracking.confirmOrder("o1"),
                () -> tracking.shipOrder("o1", "T1", "UPS_2DAY"),
                () -> tracking.deliverOrder("o1"));
    }

    private static void refused(List<ThrowingCallable> calls) {
        calls.forEach(call -> assertThatThrownBy(call).isInstanceOf(AccessDeniedException.class));
    }

    private static void allowed(List<ThrowingCallable> calls) {
        calls.forEach(call -> assertThatCode(call).doesNotThrowAnyException());
    }
}
