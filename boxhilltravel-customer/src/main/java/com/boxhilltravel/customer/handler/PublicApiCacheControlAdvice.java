package com.boxhilltravel.customer.handler;

import org.jspecify.annotations.NonNull;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.util.List;

/**
 * Adds a short edge-cacheable Cache-Control header to the public, read-only listing endpoints
 * measured as slow in #194, so Cloudflare (set up separately in #139) can serve repeat requests
 * from the edge instead of hitting the origin every time. Only these specific paths are touched -
 * personalised/account/checkout endpoints are untouched.
 */
@RestControllerAdvice
public class PublicApiCacheControlAdvice implements ResponseBodyAdvice<Object> {

    private static final String CACHE_CONTROL = "Cache-Control";
    private static final String CACHE_CONTROL_VALUE = "public, max-age=120";

    private static final List<String> CACHEABLE_PATHS = List.of(
        "/api/v1/destination/tour_counts",
        "/api/v1/destination/available_tree",
        "/api/v1/tours/list",
        "/api/v1/tours/hot",
        "/api/v1/tours/featured",
        "/api/v1/faq/list",
        "/api/v1/reviews/home",
        "/api/v1/config/list"
    );

    @Override
    public boolean supports(@NonNull MethodParameter returnType,
                            @NonNull Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body,
                                  @NonNull MethodParameter returnType,
                                  @NonNull MediaType selectedContentType,
                                  @NonNull Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  @NonNull ServerHttpRequest request,
                                  @NonNull ServerHttpResponse response) {
        if (isCacheableGetOrPost(request) && isCacheablePath(request)) {
            response.getHeaders().add(CACHE_CONTROL, CACHE_CONTROL_VALUE);
        }
        return body;
    }

    private boolean isCacheableGetOrPost(ServerHttpRequest request) {
        return HttpMethod.GET.equals(request.getMethod()) || HttpMethod.POST.equals(request.getMethod());
    }

    private boolean isCacheablePath(ServerHttpRequest request) {
        String path = request instanceof ServletServerHttpRequest servletRequest
            ? servletRequest.getServletRequest().getRequestURI()
            : request.getURI().getPath();
        return CACHEABLE_PATHS.stream().anyMatch(path::endsWith);
    }

}
