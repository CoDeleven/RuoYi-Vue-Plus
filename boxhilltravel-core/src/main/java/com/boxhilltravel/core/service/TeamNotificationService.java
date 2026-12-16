package com.boxhilltravel.core.service;

import com.boxhilltravel.core.config.NotifyProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends internal "new enquiry" / "new booking" notification emails to the team inbox.
 * A mail failure here must never affect the customer-facing request that triggered it,
 * so every send is async and swallows its own exceptions.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class TeamNotificationService {

    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;

    @Async
    public void notifyTeam(String subject, String html, String replyTo) {
        if (!notifyProperties.isEnabled() || notifyProperties.getEmail().isEmpty()) {
            return;
        }
        if (!Boolean.TRUE.equals(mailProperties.getEnabled())) {
            log.warn("Skipped team notification '{}': mail is not enabled", subject);
            return;
        }
        try {
            MailBuilder builder = MailBuilder.of()
                .to(notifyProperties.getEmail())
                .subject(subject)
                .html(html);
            if (StringUtils.isNotBlank(replyTo)) {
                builder.replyTo(replyTo);
            }
            builder.send();
        } catch (Exception e) {
            log.warn("Failed to send team notification: {}", subject, e);
        }
    }

    public String adminUrl(String path) {
        String base = notifyProperties.getAdminUrl();
        if (StringUtils.isBlank(base)) {
            return "";
        }
        return StringUtils.appendIfMissing(base, "/") + StringUtils.removeStart(path, "/");
    }

}
