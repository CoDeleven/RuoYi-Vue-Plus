package org.dromara.common.oss.util;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dromara.common.core.utils.StringUtils;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * SEO 友好的对象键文件名生成工具类
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class OssKeyNames {

    private static final int MAX_SLUG_LENGTH = 60;

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

    private static final Pattern MEANINGLESS_NAME = Pattern.compile(
        "^(img|image|dsc|photo|pic|picture)[-_]?\\d*$|^screenshot([-_].*)?$"
    );

    /**
     * 根据原始文件名（不含扩展名）生成 SEO 友好的短横线拼接名；
     * 当原始名无意义（相机命名、纯数字、非拉丁文字等）时返回空字符串，由调用方回退处理。
     *
     * @param originalFileName 原始文件名（可包含扩展名）
     * @return 规范化后的 slug，若无法生成有意义的 slug 则返回空字符串
     */
    public static String slug(String originalFileName) {
        if (StringUtils.isBlank(originalFileName)) {
            return StringUtils.EMPTY;
        }
        String base = stripExtension(originalFileName);
        String normalized = Normalizer.normalize(base, Normalizer.Form.NFKD)
            .replaceAll("\\p{M}", "")
            .toLowerCase();
        String slug = NON_ALNUM.matcher(normalized).replaceAll("-");
        slug = slug.replaceAll("^-+|-+$", "");
        if (slug.length() > MAX_SLUG_LENGTH) {
            slug = slug.substring(0, MAX_SLUG_LENGTH);
            slug = slug.replaceAll("-+$", "");
            int lastDash = slug.lastIndexOf('-');
            if (lastDash > 0) {
                slug = slug.substring(0, lastDash);
            }
        }
        if (isMeaningless(slug)) {
            return StringUtils.EMPTY;
        }
        return slug;
    }

    private static boolean isMeaningless(String slug) {
        if (StringUtils.isBlank(slug)) {
            return true;
        }
        if (slug.chars().allMatch(Character::isDigit)) {
            return true;
        }
        return MEANINGLESS_NAME.matcher(slug).matches();
    }

    private static String stripExtension(String fileName) {
        int index = fileName.lastIndexOf('.');
        return index < 0 ? fileName : fileName.substring(0, index);
    }

}
