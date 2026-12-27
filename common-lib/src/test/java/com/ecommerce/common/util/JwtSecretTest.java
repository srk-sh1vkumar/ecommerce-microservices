package com.ecommerce.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.support.PropertySourcesPlaceholderConfigurer;
import org.springframework.core.env.SystemEnvironmentPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Creates JwtUtil the way a service does, with the key from the environment. */
class JwtSecretTest {

    private static final String KEY_A = "a".repeat(32);
    private static final String KEY_B = "b".repeat(32);

    @Test
    @DisplayName("Tokens are signed with JWT_SECRET")
    void usesSecretFromEnvironment() {
        try (var first = start(Map.of("JWT_SECRET", KEY_A));
             var same = start(Map.of("JWT_SECRET", KEY_A));
             var other = start(Map.of("JWT_SECRET", KEY_B))) {
            String token = first.getBean(JwtUtil.class).generateToken("a@example.com");

            assertThat(same.getBean(JwtUtil.class).validateToken(token)).isTrue();
            assertThat(other.getBean(JwtUtil.class).validateToken(token)).isFalse();
        }
    }

    @Test
    @DisplayName("A service does not start without a long enough JWT_SECRET")
    void refusesMissingOrShortSecret() {
        for (Map<String, Object> environment : java.util.List.<Map<String, Object>>of(
                Map.of(), Map.of("JWT_SECRET", ""), Map.of("JWT_SECRET", "a".repeat(31)))) {
            assertThatThrownBy(() -> start(environment).close())
                    .isInstanceOf(BeanCreationException.class)
                    .hasStackTraceContaining("JWT_SECRET");
        }
    }

    private static AnnotationConfigApplicationContext start(Map<String, Object> environment) {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        // Replaces the real environment, so a JWT_SECRET on this machine has no effect
        context.getEnvironment().getPropertySources().replace("systemEnvironment",
                new SystemEnvironmentPropertySource("systemEnvironment", environment));
        context.registerBean(PropertySourcesPlaceholderConfigurer.class);
        context.register(JwtUtil.class);
        context.refresh();
        return context;
    }
}
