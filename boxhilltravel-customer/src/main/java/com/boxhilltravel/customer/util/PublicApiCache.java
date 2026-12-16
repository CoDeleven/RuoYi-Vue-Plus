package com.boxhilltravel.customer.util;

import jakarta.servlet.http.HttpServletResponse;
import org.dromara.common.core.utils.ServletUtils;
import org.dromara.common.redis.utils.RedisUtils;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Short-lived caching for public, read-only customer endpoints (destinations, tours list, FAQ,
 * home config). These are called on almost every page view and change only when staff edit
 * content in the admin, so a few minutes of staleness is an acceptable trade-off for not hitting
 * the database on every request (#194).
 */
public final class PublicApiCache {

    private static final String KEY_PREFIX = "public_api_cache:";

    private PublicApiCache() {
    }

    /** Returns the cached value for {@code key}, computing and caching it via {@code loader} on a miss. */
    public static <T> T get(String key, Duration ttl, Supplier<T> loader) {
        String cacheKey = KEY_PREFIX + key;
        T cached = RedisUtils.getCacheObject(cacheKey);
        if (cached != null) {
            return cached;
        }
        T value = loader.get();
        if (value != null) {
            RedisUtils.setCacheObject(cacheKey, value, ttl);
        }
        return value;
    }

    /**
     * Sets a public, edge-cacheable Cache-Control header on the current response, so Cloudflare
     * can also cache the response for a short time (#139 handles the Cloudflare-side cache rule).
     */
    public static void setCacheControl(int maxAgeSeconds) {
        HttpServletResponse response = ServletUtils.getResponse();
        if (response != null) {
            response.setHeader("Cache-Control", "public, max-age=" + maxAgeSeconds);
        }
    }

}
