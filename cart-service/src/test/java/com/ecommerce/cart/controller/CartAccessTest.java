package com.ecommerce.cart.controller;

import com.ecommerce.cart.dto.AddToCartRequest;
import com.ecommerce.cart.service.ICartService;
import com.ecommerce.common.security.MethodSecurityConfig;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

/** Checks who may read and change a cart. */
@SpringJUnitConfig({CartController.class, MethodSecurityConfig.class})
class CartAccessTest {

    private static final String OWNER = "ann@example.com";

    @Autowired
    private CartController controller;

    @MockBean
    private ICartService cartService;

    @Test
    @WithMockUser(username = "bob@example.com")
    @DisplayName("Another customer cannot use the cart")
    void otherCustomerIsRefused() {
        for (ThrowingCallable call : everyCall(OWNER)) {
            assertThatThrownBy(call).isInstanceOf(AccessDeniedException.class);
        }
        verifyNoInteractions(cartService);
    }

    @Test
    @WithMockUser(username = OWNER)
    @DisplayName("The owner can use the cart, whatever the letter case of the email")
    void ownerIsAllowed() {
        for (ThrowingCallable call : everyCall("Ann@Example.com")) {
            assertThatCode(call).doesNotThrowAnyException();
        }
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    @DisplayName("An admin can use any cart")
    void adminIsAllowed() {
        for (ThrowingCallable call : everyCall(OWNER)) {
            assertThatCode(call).doesNotThrowAnyException();
        }
    }

    private List<ThrowingCallable> everyCall(String email) {
        AddToCartRequest request = new AddToCartRequest();
        request.setUserEmail(email);
        return List.of(
                () -> controller.getCartItems(email),
                () -> controller.addToCart(request),
                () -> controller.updateCartItemQuantity(email, "p1", 2),
                () -> controller.removeFromCart(email, "p1"),
                () -> controller.clearCart(email),
                () -> controller.getCartTotal(email));
    }
}
