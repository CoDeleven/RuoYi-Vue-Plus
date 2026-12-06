package org.dromara.common.web.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 验证码 配置属性
 *
 * @author Lion Li
 */
@Data
@ConfigurationProperties(prefix = "captcha")
public class CaptchaProperties {

    /**
     * 是否启用验证码校验。
     */
    private Boolean enable;

    /**
     * 验证码类型
     */
    private String type;

    /**
     * 数字验证码位数
     */
    private Integer numberLength;

    /**
     * 字符验证码长度
     */
    private Integer charLength;

    /**
     * 不使用图片验证码的客户端 id（如官网前台 boxhilltravel_h5）。
     * 这些客户端的密码登录跳过图片验证码，但只允许 app_user（前台客户）账号登录，
     * 后台账号必须走需要验证码的管理端客户端。
     */
    private List<String> exemptClientIds = new ArrayList<>();
}
