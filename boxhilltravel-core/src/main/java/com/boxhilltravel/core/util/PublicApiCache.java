package com.boxhilltravel.core.util;

import cn.hutool.crypto.SecureUtil;
import org.dromara.common.json.utils.JsonUtils;
import org.dromara.common.redis.utils.RedisUtils;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Short-lived cache for public, read-only customer API responses (destination/tour/faq/review
 * listings), so every visitor hitting the same query within a few minutes doesn't re-run the same
 * expensive database work (#194). Lives in boxhilltravel-core, not boxhilltravel-customer, so the
 * admin-side (boxhilltravel-manager) edit/add/delete paths can evict the same cache names when
 * their data changes, without boxhilltravel-manager depending on boxhilltravel-customer.
 */
public final class PublicApiCache {

    private static final String KEY_PREFIX = "public_api_cache:";

    /** Short enough that an admin edit becomes visible soon even without an explicit evict. */
    public static final Duration DEFAULT_TTL = Duration.ofMinutes(3);

    public static final String DESTINATION_TOUR_COUNTS = "destination_tour_counts";
    public static final String DESTINATION_AVAILABLE_TREE = "destination_available_tree";
    public static final String TOUR_LIST = "tour_list";
    public static final String TOUR_HOT = "tour_hot";
    public static final String TOUR_FEATURED = "tour_featured";
    public static final String FAQ_LIST = "faq_list";
    public static final String REVIEW_HOME = "review_home";

    private PublicApiCache() {
    }

    public static <T> T getOrLoad(String cacheName, String keySuffix, Duration ttl, Supplier<T> loader) {
        String key = buildKey(cacheName, keySuffix);
        T cached = RedisUtils.getCacheObject(key);
        if (cached != null) {
            return cached;
        }
        T value = loader.get();
        if (value != null) {
            RedisUtils.setCacheObject(key, value, ttl);
        }
        return value;
    }

    public static <T> T getOrLoad(String cacheName, String keySuffix, Supplier<T> loader) {
        return getOrLoad(cacheName, keySuffix, DEFAULT_TTL, loader);
    }

    /** Stable key suffix for request parameters that can't be used as a Redis key verbatim (an object, a list, null). */
    public static String hashKey(Object params) {
        return SecureUtil.md5(JsonUtils.toJsonString(params == null ? "" : params));
    }

    /** Evicts every cached entry for a cache name, e.g. after an admin add/edit/delete changes its data. */
    public static void evict(String cacheName) {
        RedisUtils.deleteKeys(buildKey(cacheName, "*"));
    }

    private static String buildKey(String cacheName, String keySuffix) {
        return KEY_PREFIX + cacheName + ":" + keySuffix;
    }

}
