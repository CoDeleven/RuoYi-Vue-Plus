package com.boxhilltravel.customer.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.constant.EnquiryCategory;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysTour;
import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.TeamNotificationService;
import com.boxhilltravel.customer.service.ICustomerContactUsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.constant.SystemConstants;
import org.dromara.common.core.enums.UserType;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.MapstructUtils;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.dromara.common.satoken.utils.LoginHelper;
import org.dromara.system.domain.SysUser;
import org.dromara.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Customer contact us service implementation.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class CustomerContactUsServiceImpl implements ICustomerContactUsService {

    private static final int READ_STATUS_UNREAD = 0;
    private static final DateTimeFormatter SUBMIT_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** How long we ask the customer to expect a reply within, in the acknowledgement email. */
    private static final int REPLY_WITHIN_HOURS = 24;

    // Keep in sync with the website's useFormBotCheck composable (app/composables/useFormBotCheck.ts)
    private static final long MIN_SUBMIT_MILLIS = 3000L;

    private final CustomerContactUsMapper contactUsMapper;
    private final HolidaysTourMapper tourMapper;
    private final SysUserMapper userMapper;
    private final TeamNotificationService teamNotificationService;
    private final MailProperties mailProperties;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean submit(CustomerContactUsBo bo, String ipAddress) {
        if (looksLikeBot(bo)) {
            // Pretend it worked so a bot can't learn it was caught: don't persist the row and
            // don't send any "new enquiry" notification.
            return true;
        }
        if (bo.getTourId() != null && tourMapper.selectById(bo.getTourId()) == null) {
            throw new ServiceException("Tour not found");
        }
        CustomerContactUs add = MapstructUtils.convert(bo, CustomerContactUs.class);
        if (add == null) {
            throw new ServiceException("Contact us request is required");
        }
        normalize(add);
        inferEnquiryCategory(add);
        linkCustomerAccount(add);
        add.setIpAddress(StringUtils.trim(ipAddress));
        add.setReadStatus(READ_STATUS_UNREAD);
        add.setReadTime(null);
        LocalDateTime now = LocalDateTime.now();
        add.setCreateTime(now);
        add.setUpdateTime(now);
        boolean saved = contactUsMapper.insert(add) > 0;
        if (saved) {
            notifyTeamOfNewEnquiry(add);
            sendAcknowledgementEmail(add);
        }
        return saved;
    }

    /** #142 1.3: an explicit category is trusted as-is; otherwise it's inferred from the legacy
     * free-text enquiry type, same list as the backfill migration. */
    private void inferEnquiryCategory(CustomerContactUs add) {
        if (StringUtils.isNotBlank(add.getEnquiryCategory())) {
            return;
        }
        add.setEnquiryCategory(EnquiryCategory.TAILOR_MADE_ENQUIRY_TYPES.contains(add.getEnquiryType())
            ? EnquiryCategory.TAILOR_MADE : EnquiryCategory.GENERAL);
    }

    /** #142 1.3: a logged-in customer is linked directly; otherwise matched by email against an
     * existing customer account. Never creates an account. */
    private void linkCustomerAccount(CustomerContactUs add) {
        if (LoginHelper.isLogin() && UserType.APP_USER.equals(LoginHelper.getUserType())) {
            add.setCustomerUserId(LoginHelper.getUserId());
            return;
        }
        if (StringUtils.isBlank(add.getEmailAddress())) {
            return;
        }
        SysUser user = userMapper.selectOne(Wrappers.lambdaQuery(SysUser.class)
            .eq(SysUser::getEmail, add.getEmailAddress())
            .eq(SysUser::getUserType, UserType.APP_USER.getUserType())
            .eq(SysUser::getDelFlag, SystemConstants.NORMAL)
            .last("limit 1"));
        if (user != null) {
            add.setCustomerUserId(user.getUserId());
        }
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

    /** #142 1.7: "Enquiry received" - only sent when an email address was actually given. A
     * failed send never rolls back the enquiry itself. */
    private void sendAcknowledgementEmail(CustomerContactUs contactUs) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || StringUtils.isBlank(contactUs.getEmailAddress())) {
            return;
        }
        try {
            StringBuilder html = new StringBuilder();
            html.append("<p>Hi ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(contactUs.getFullName(), "there"))).append(",</p>");
            html.append("<p>Thanks for getting in touch with BoxHillTravel. We'll reply within ")
                .append(REPLY_WITHIN_HOURS).append(" working hours.</p>");
            html.append("<p><strong>Your message:</strong><br>")
                .append(HtmlUtils.htmlEscape(StringUtils.blankToDefault(contactUs.getMessage(), "-")).replace("\n", "<br>")).append("</p>");
            html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
            MailBuilder.of()
                .to(contactUs.getEmailAddress())
                .subject("We've received your enquiry - BoxHillTravel")
                .html(html.toString())
                .send();
        } catch (Exception ex) {
            log.warn("Failed to send the enquiry-received acknowledgement email, contactUsId={}", contactUs.getId(), ex);
        }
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
        add.setDestination(StringUtils.trim(add.getDestination()));
        add.setTravelWhen(StringUtils.trim(add.getTravelWhen()));
        add.setBudgetPerPerson(StringUtils.trim(add.getBudgetPerPerson()));
        add.setReplyChannel(StringUtils.blankToDefault(StringUtils.trim(add.getReplyChannel()), null));
        add.setSourcePage(StringUtils.trim(add.getSourcePage()));
    }
}
