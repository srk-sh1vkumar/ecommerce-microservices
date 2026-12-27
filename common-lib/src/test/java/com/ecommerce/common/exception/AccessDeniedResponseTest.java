package com.ecommerce.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.method.annotation.ExceptionHandlerMethodResolver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class AccessDeniedResponseTest {

    @Test
    @DisplayName("A refused request gets 403, not 500")
    void refusedRequestIsForbidden() throws Exception {
        AccessDeniedException refusal = new AccessDeniedException("Access Denied");
        var method = new ExceptionHandlerMethodResolver(GlobalExceptionHandler.class).resolveMethod(refusal);

        ResponseEntity<?> response = (ResponseEntity<?>) method.invoke(
                new GlobalExceptionHandler(), refusal, mock(HttpServletRequest.class));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
