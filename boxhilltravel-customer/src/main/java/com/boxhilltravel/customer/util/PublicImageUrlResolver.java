package com.boxhilltravel.customer.util;

import org.dromara.common.core.utils.StringUtils;
import org.dromara.system.api.OssService;

/**
 * Resolves a tour/destination image field into a stable HTTPS url for the public customer API.
 * <p>
 * Cover/map/destination image columns historically stored the literal upload URL instead of an
 * OSS id; for a bucket configured as private that URL carries a one-time, time-limited signature
 * baked in at upload time, which eventually expires. A separate migration tool re-uploads those
 * files and replaces the column with an OSS id, matching how the photo gallery ({@code images})
 * field already works.
 * <p>
 * This resolver supports both shapes of stored value:
 * <ul>
 *     <li>an OSS id (numeric) is resolved through {@link OssService#selectPublicUrlByIds(String)},
 *     which returns a fixed, non-expiring HTTPS link for public files (and only falls back to a
 *     presigned link if the backing bucket/file is genuinely marked private);</li>
 *     <li>a legacy literal URL is upgraded to HTTPS and has any query-string signature stripped,
 *     since it cannot be re-signed without the original OSS id.</li>
 * </ul>
 */
public final class PublicImageUrlResolver {

    private static final String HTTP_PREFIX = "http://";

    private PublicImageUrlResolver() {
    }

    /**
     * Resolve a single stored image reference (OSS id or legacy URL) into a public image url.
     *
     * @param ossService service used to resolve OSS id references
     * @param value      the stored field value, may be blank, an OSS id, or a legacy URL
     * @return a public HTTPS url, or {@code null} when nothing can be resolved
     */
    public static String resolve(OssService ossService, String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        String trimmed = value.trim();
        if (isOssId(trimmed)) {
            String resolved = ossService.selectPublicUrlByIds(trimmed);
            return StringUtils.isBlank(resolved) ? null : resolved;
        }
        return stripLegacySignedUrl(trimmed);
    }

    private static boolean isOssId(String value) {
        return value.matches("\\d+");
    }

    private static String stripLegacySignedUrl(String url) {
        int queryIndex = url.indexOf('?');
        String withoutQuery = queryIndex >= 0 ? url.substring(0, queryIndex) : url;
        if (StringUtils.startsWithIgnoreCase(withoutQuery, HTTP_PREFIX)) {
            return "https://" + withoutQuery.substring(HTTP_PREFIX.length());
        }
        return withoutQuery;
    }
}
