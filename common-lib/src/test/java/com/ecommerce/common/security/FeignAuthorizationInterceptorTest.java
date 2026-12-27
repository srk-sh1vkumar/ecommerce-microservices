package com.ecommerce.common.security;

import feign.RequestTemplate;
import feign.Target;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FeignAuthorizationInterceptorTest {

    private final FeignAuthorizationInterceptor interceptor = new FeignAuthorizationInterceptor();
    private final RequestTemplate template = new RequestTemplate();

    @BeforeEach
    void setUp() {
        givenTarget("http://product-service");
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("Passes the caller's token on to the next service")
    void forwardsBearerToken() {
        givenRequestWithAuthorization("Bearer abc");

        interceptor.apply(template);

        assertThat(template.headers().get("Authorization")).containsExactly("Bearer abc");
    }

    @Test
    @DisplayName("Forwards only bearer tokens")
    void ignoresOtherSchemes() {
        givenRequestWithAuthorization("Basic abc");

        interceptor.apply(template);

        assertThat(template.headers()).doesNotContainKey("Authorization");
    }

    @Test
    @DisplayName("Does nothing outside a web request")
    void ignoresCallsWithoutRequest() {
        interceptor.apply(template);

        assertThat(template.headers()).doesNotContainKey("Authorization");
    }

    @Test
    @DisplayName("Keeps a token that the client set itself")
    void keepsExistingHeader() {
        givenRequestWithAuthorization("Bearer abc");
        template.header("Authorization", "Bearer own");

        interceptor.apply(template);

        assertThat(template.headers().get("Authorization")).containsExactly("Bearer own");
    }

    @Test
    @DisplayName("Does not send the token to a client with a fixed address")
    void ignoresFixedAddress() {
        givenRequestWithAuthorization("Bearer abc");
        givenTarget("https://api.example.com");

        interceptor.apply(template);

        assertThat(template.headers()).doesNotContainKey("Authorization");
    }

    private void givenTarget(String url) {
        template.feignTarget(new Target.HardCodedTarget<>(Object.class, "product-service", url));
    }

    private static void givenRequestWithAuthorization(String value) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("Authorization")).thenReturn(value);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
