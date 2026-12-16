package com.boxhilltravel.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Customer-facing auth settings: "keep me signed in" session length and password reset token
 * lifetime (#124).
 */
@Data
@ConfigurationProperties(prefix = "boxhilltravel.auth")
public class CustomerAuthProperties {

    /**
     * Session length in seconds when the customer ticks "keep me signed in" at login. Default 30 days.
     */
    private long rememberMeTimeoutSeconds = 60L * 60 * 24 * 30;

    /**
     * How long a password reset link stays valid, in minutes.
     */
    private long passwordResetTokenMinutes = 30;

}
