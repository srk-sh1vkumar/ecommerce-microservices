package com.ecommerce.user.security;

import com.ecommerce.common.util.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Fails if this service brings its own JWT library that the shared code cannot use. */
class TokenLibraryTest {

    @Test
    @DisplayName("This service can read the tokens it creates")
    void readsOwnToken() {
        JwtUtil jwtUtil = new JwtUtil("test-key-that-is-only-used-in-this-test");

        String token = jwtUtil.generateTokenWithRole("ann@example.com", "USER");

        assertThat(jwtUtil.validateToken(token)).isTrue();
        assertThat(jwtUtil.getEmailFromToken(token)).isEqualTo("ann@example.com");
    }
}
