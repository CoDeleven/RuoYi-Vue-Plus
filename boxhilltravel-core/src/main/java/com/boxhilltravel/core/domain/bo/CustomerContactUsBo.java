package com.boxhilltravel.core.domain.bo;

import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.utils.ContactPreferenceValidator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.core.validate.AddGroup;
import org.dromara.common.core.validate.EditGroup;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Customer contact us business object.
 */
@Data
@AutoMapper(target = CustomerContactUs.class, reverseConvertGenerate = false)
public class CustomerContactUsBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "Full name is required", groups = { AddGroup.class })
    @Size(max = 100, message = "Full name cannot exceed 100 characters", groups = { AddGroup.class })
    private String fullName;

    @Email(message = "Invalid email address", groups = { AddGroup.class })
    @Size(max = 100, message = "Email address cannot exceed 100 characters", groups = { AddGroup.class })
    private String emailAddress;

    /**
     * Same rule as the website forms: digits with optional +, spaces, brackets, dots or dashes, at least 7 digits
     */
    @Size(max = 30, message = "Phone number cannot exceed 30 characters", groups = { AddGroup.class })
    @Pattern(regexp = "^$|^\\+?(?:[\\s().-]*\\d){7,20}[\\s().-]*$",
        message = "Please enter a valid phone number with country code", groups = { AddGroup.class })
    private String phoneNumber;

    @Size(max = 50, message = "Enquiry type cannot exceed 50 characters", groups = { AddGroup.class })
    private String enquiryType;

    @NotBlank(message = "Message is required", groups = { AddGroup.class })
    @Size(max = 2000, message = "Message cannot exceed 2000 characters", groups = { AddGroup.class })
    private String message;

    private Integer readStatus;

    private LocalDateTime readTime;

    /** Query filter only (#152 B11). */
    private Integer handleStatus;

    /** Query filter only (#152 B11). */
    private Long assigneeId;

    private String ipAddress;

    @Pattern(regexp = "^$|^(WHATSAPP|WECHAT|TELEGRAM|LINE|VIBER|OTHER)$", message = "Invalid messaging app", groups = { AddGroup.class })
    private String messagingApp;

    @Size(max = 30, message = "Messaging app name cannot exceed 30 characters", groups = { AddGroup.class })
    private String messagingAppName;

    @Size(max = 60, message = "Messaging ID cannot exceed 60 characters", groups = { AddGroup.class })
    private String messagingId;

    @Pattern(regexp = "^$|^(EMAIL|PHONE|WHATSAPP|WECHAT|OTHER_APP)$", message = "Invalid preferred contact method", groups = { AddGroup.class })
    private String preferredContactMethod;

    @Pattern(regexp = "^$|^(ANY|MORNING|AFTERNOON|EVENING)$", message = "Invalid best contact time", groups = { AddGroup.class })
    private String bestContactTime;

    /**
     * Cloudflare Turnstile token from the form; only checked, never stored
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String turnstileToken;

    /**
     * Honeypot field from the website form (field name "website"). A real visitor never fills
     * this in; only checked, never stored.
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String website;

    /**
     * Epoch millis of when the form was rendered on the website, from the bot-check composable.
     * A submission that arrives within ~3 seconds of this is treated as automated. Only checked,
     * never stored.
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private Long formStartedAt;

    private Map<String, Object> params = new HashMap<>();

    // Trimmed on the way in, so a stray space doesn't fail the format checks
    public void setEmailAddress(String emailAddress) {
        this.emailAddress = StringUtils.trim(emailAddress);
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = StringUtils.trim(phoneNumber);
    }

    /**
     * The free-quote form accepts an email address, phone number or messaging ID (e.g. a WeChat ID
     * with no phone), so at least one contact channel is required.
     */
    @JsonIgnore
    @AssertTrue(message = "Email address, phone number or messaging ID is required", groups = { AddGroup.class })
    public boolean isContactProvided() {
        return StringUtils.isNotBlank(emailAddress) || StringUtils.isNotBlank(phoneNumber) || StringUtils.isNotBlank(messagingId);
    }

    @JsonIgnore
    @AssertTrue(message = "Messaging ID is required when a messaging app is selected", groups = { AddGroup.class })
    public boolean isMessagingIdProvidedWhenAppSelected() {
        return StringUtils.isBlank(messagingApp) || StringUtils.isNotBlank(messagingId);
    }

    @JsonIgnore
    @AssertTrue(message = "A messaging app name is required when 'Other' is selected", groups = { AddGroup.class })
    public boolean isMessagingAppNameProvidedWhenOther() {
        return !"OTHER".equals(messagingApp) || StringUtils.isNotBlank(messagingAppName);
    }

    @JsonIgnore
    @AssertTrue(message = "The preferred contact method needs a matching contact detail", groups = { AddGroup.class })
    public boolean isPreferredContactMethodSatisfied() {
        return ContactPreferenceValidator.isSatisfied(preferredContactMethod, emailAddress, phoneNumber, messagingApp);
    }

}
