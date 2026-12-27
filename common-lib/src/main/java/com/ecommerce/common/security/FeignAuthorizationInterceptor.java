package com.ecommerce.common.security;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import feign.Target;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.net.URI;

/**
 * Passes the caller's bearer token on when one service calls another,
 * because every service requires an authenticated request.
 *
 * <p>The token goes only to services found by name through Eureka. Clients with
 * a fixed URL may point outside the platform, so they never receive it.
 */
@Component
public class FeignAuthorizationInterceptor implements RequestInterceptor {

    private static final String BEARER_PREFIX = "Bearer ";

    @Override
    public void apply(RequestTemplate template) {
        if (template.headers().containsKey(HttpHeaders.AUTHORIZATION) || !isDiscoveredService(template.feignTarget())) {
            return;
        }

        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String authorization = attributes.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
            if (authorization != null && authorization.startsWith(BEARER_PREFIX)) {
                template.header(HttpHeaders.AUTHORIZATION, authorization);
            }
        }
    }

    private static boolean isDiscoveredService(Target<?> target) {
        return target != null && target.name().equals(URI.create(target.url()).getHost());
    }
}
