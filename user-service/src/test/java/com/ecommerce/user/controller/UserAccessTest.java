package com.ecommerce.user.controller;

import com.ecommerce.common.security.MethodSecurityConfig;
import com.ecommerce.user.entity.User;
import com.ecommerce.user.repository.UserRepository;
import com.ecommerce.user.service.IUserService;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Checks who may read and change a profile. */
@SpringJUnitConfig({UserControllerEnhanced.class, MethodSecurityConfig.class, UserAccessTest.Config.class})
class UserAccessTest {

    private static final String OWNER = "ann@example.com";

    @Configuration
    @ComponentScan("com.ecommerce.user.security")
    static class Config {
    }

    @Autowired
    private UserControllerEnhanced controller;

    @MockBean
    private IUserService userService;

    @MockBean
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        User ann = new User();
        ann.setEmail(OWNER);
        when(userRepository.findById("u1")).thenReturn(Optional.of(ann));
    }

    @Test
    @WithMockUser(username = "bob@example.com")
    @DisplayName("Another customer cannot read or change the profile")
    void otherCustomerIsRefused() {
        assertThatThrownBy(() -> controller.getUserByEmail(OWNER)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> controller.updateProfile("u1", new User()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(userService);
    }

    @Test
    @WithMockUser(username = OWNER)
    @DisplayName("The owner can read and change the profile")
    void ownerIsAllowed() {
        assertThatCode(() -> controller.getUserByEmail(OWNER)).doesNotThrowAnyException();
        assertThatCode(() -> controller.updateProfile("u1", new User())).doesNotThrowAnyException();
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    @DisplayName("An admin can read and change any profile")
    void adminIsAllowed() {
        assertThatCode(() -> controller.getUserByEmail(OWNER)).doesNotThrowAnyException();
        assertThatCode(() -> controller.updateProfile("u1", new User())).doesNotThrowAnyException();
    }
}
