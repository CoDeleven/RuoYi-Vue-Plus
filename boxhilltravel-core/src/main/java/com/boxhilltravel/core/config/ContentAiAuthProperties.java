package com.boxhilltravel.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Login settings for the content-only AI service account (#153): a long-lived admin session,
 * scoped to one role so a tampered client request can never grant it to anyone else.
 */
@Data
@ConfigurationProperties(prefix = "boxhilltravel.auth.content-ai")
public class ContentAiAuthProperties {

    /**
     * Role key (sys_role.role_key) whose members get the long session on password login.
     */
    private String roleKey = "content-ai";

    /**
     * Session length in seconds for that role. Default 180 days; still revocable at any time
     * by disabling the user or forcing the session offline from System > Online Users.
     */
    private long timeoutSeconds = 60L * 60 * 24 * 180;

}
