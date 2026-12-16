package com.boxhilltravel.customer.service.impl;

import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.service.TeamNotificationService;
import com.boxhilltravel.customer.service.ICustomerContactUsService;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.MapstructUtils;
import org.dromara.common.core.utils.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Customer contact us service implementation.
 */
@RequiredArgsConstructor
@Service
public class CustomerContactUsServiceImpl implements ICustomerContactUsService {

    private static final int READ_STATUS_UNREAD = 0;
    private static final DateTimeFormatter SUBMIT_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // Keep in sync with the website's useFormBotCheck composable (app/composables/useFormBotCheck.ts)
    private static final long MIN_SUBMIT_MILLIS = 3000L;

    private final CustomerContactUsMapper contactUsMapper;
    private final TeamNotificationService teamNotificationService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean submit(CustomerContactUsBo bo, String ipAddress) {
        if (looksLikeBot(bo)) {
            // Pretend it worked so a bot can't learn it was caught: don't persist the row and
            // don't send any "new enquiry" notification.
            return true;
        }
        CustomerContactUs add = MapstructUtils.convert(bo, CustomerContactUs.class);
        if (add == null) {
            throw new ServiceException("Contact us request is required");
        }
        normalize(add);
        add.setIpAddress(StringUtils.trim(ipAddress));
        add.setReadStatus(READ_STATUS_UNREAD);
        add.setReadTime(null);
        LocalDateTime now = LocalDateTime.now();
        add.setCreateTime(now);
        add.setUpdateTime(now);
        boolean saved = contactUsMapper.insert(add) > 0;
        if (saved) {
            notifyTeamOfNewEnquiry(add);
        }
        return saved;
    }

    private void notifyTeamOfNewEnquiry(CustomerContactUs contactUs) {
        String subjectLine = StringUtils.isNotBlank(contactUs.getEnquiryType()) ? contactUs.getEnquiryType() : "General";
        String subject = "New enquiry: " + StringUtils.blankToDefault(contactUs.getFullName(), "Unknown") + " – " + subjectLine;
        // All of these are attacker-controlled (public, unauthenticated endpoint), so they must be
        // HTML-escaped before going into the HTML email the team reads.
        StringBuilder html = new StringBuilder();
        html.append("<p><strong>Name:</strong> ").append(HtmlUtils.htmlEscape(StringUtils.blankToDefault(contactUs.getFullName(), "-"))).append("</p>");
        html.append("<p><strong>Email:</strong> ").append(HtmlUtils.htmlEscape(StringUtils.blankToDefault(contactUs.getEmailAddress(), "-"))).append("</p>");
        html.append("<p><strong>Phone:</strong> ").append(HtmlUtils.htmlEscape(StringUtils.blankToDefault(contactUs.getPhoneNumber(), "-"))).append("</p>");
        html.append("<p><strong>Source:</strong> ").append(HtmlUtils.htmlEscape(StringUtils.blankToDefault(contactUs.getEnquiryType(), "-"))).append("</p>");
        html.append("<p><strong>Message:</strong><br>").append(HtmlUtils.htmlEscape(StringUtils.blankToDefault(contactUs.getMessage(), "-")).replace("\n", "<br>")).append("</p>");
        html.append("<p><strong>Submitted:</strong> ").append(contactUs.getCreateTime().format(SUBMIT_TIME_FORMAT)).append("</p>");
        String adminLink = teamNotificationService.adminUrl("boxhilltravel_manager/contact_us");
        if (StringUtils.isNotBlank(adminLink)) {
            html.append("<p><a href=\"").append(adminLink).append("\">View in admin</a></p>");
        }
        teamNotificationService.notifyTeam(subject, html.toString(), contactUs.getEmailAddress());
    }

    // Honeypot filled in, or the form was submitted suspiciously fast after it rendered
    private boolean looksLikeBot(CustomerContactUsBo bo) {
        if (StringUtils.isNotBlank(bo.getWebsite())) {
            return true;
        }
        Long startedAt = bo.getFormStartedAt();
        return startedAt != null && System.currentTimeMillis() - startedAt < MIN_SUBMIT_MILLIS;
    }

    // email_address, phone_number and enquiry_type are NOT NULL columns, but only one contact
    // channel is required, so a missing value is stored as an empty string
    private void normalize(CustomerContactUs add) {
        add.setFullName(StringUtils.trim(add.getFullName()));
        add.setEmailAddress(StringUtils.blankToDefault(StringUtils.trim(add.getEmailAddress()), ""));
        add.setPhoneNumber(StringUtils.blankToDefault(StringUtils.trim(add.getPhoneNumber()), ""));
        add.setEnquiryType(StringUtils.blankToDefault(StringUtils.trim(add.getEnquiryType()), ""));
        add.setMessage(StringUtils.trim(add.getMessage()));
        String messagingApp = StringUtils.blankToDefault(StringUtils.trim(add.getMessagingApp()), null);
        add.setMessagingApp(messagingApp);
        // Clear the app name/ID when no app is selected, so a cleared app doesn't leave a stale ID behind
        add.setMessagingAppName(messagingApp == null ? null : StringUtils.trim(add.getMessagingAppName()));
        add.setMessagingId(messagingApp == null ? null : StringUtils.trim(add.getMessagingId()));
        add.setPreferredContactMethod(StringUtils.blankToDefault(StringUtils.trim(add.getPreferredContactMethod()), null));
        add.setBestContactTime(StringUtils.blankToDefault(StringUtils.trim(add.getBestContactTime()), null));
    }
}
