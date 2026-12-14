package com.boxhilltravel.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Internal team notification settings (new enquiries, new paid bookings).
 */
@Data
@ConfigurationProperties(prefix = "boxhilltravel.notify")
public class NotifyProperties {

    private boolean enabled = true;

    private List<String> email = new ArrayList<>();

    /**
     * Admin site base URL, used to build links in notification emails.
     */
    private String adminUrl = "";

    /**
     * From/reply-to address used when staff reply to a customer message directly (shared inbox).
     */
    private String replyFromEmail = "info@boxhilltravel.com";

    /**
     * Public website base URL, used to build links in customer-facing emails (e.g. emailed itineraries).
     */
    private String siteUrl = "https://boxhilltravel.com";

}
