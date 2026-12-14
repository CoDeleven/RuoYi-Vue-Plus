package com.boxhilltravel.customer.domain.bo;

import com.boxhilltravel.core.constant.ContactPreferenceConstants;
import com.boxhilltravel.core.utils.ContactPreferenceValidator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.dromara.common.core.utils.StringUtils;

/**
 * Customer profile update request.
 */
@Data
public class UpdateCustomerProfileBo {

    @Valid
    @NotNull(message = "Contact info is required")
    private ContactInfo contactInfo;

    @Data
    public static class ContactInfo {

        private String mailingAddress;

        private String city;

        private String postalCode;

        private String region;

        private String country;

        private String contactEmail;

        private String phone;

        @Pattern(regexp = "^$|^(WHATSAPP|WECHAT|TELEGRAM|LINE|VIBER|OTHER)$", message = "Invalid messaging app")
        private String messagingApp;

        @Size(max = 30, message = "Messaging app name cannot exceed 30 characters")
        private String messagingAppName;

        @Size(max = 60, message = "Messaging ID cannot exceed 60 characters")
        private String messagingId;

        @Pattern(regexp = "^$|^(EMAIL|PHONE|WHATSAPP|WECHAT|OTHER_APP)$", message = "Invalid preferred contact method")
        private String preferredContactMethod;

        @Pattern(regexp = "^$|^(ANY|MORNING|AFTERNOON|EVENING)$", message = "Invalid best contact time")
        private String bestContactTime;

        @JsonIgnore
        @AssertTrue(message = "Messaging ID is required when a messaging app is selected")
        public boolean isMessagingIdProvidedWhenAppSelected() {
            return StringUtils.isBlank(messagingApp) || StringUtils.isNotBlank(messagingId);
        }

        @JsonIgnore
        @AssertTrue(message = "A messaging app name is required when 'Other' is selected")
        public boolean isMessagingAppNameProvidedWhenOther() {
            return !"OTHER".equals(messagingApp) || StringUtils.isNotBlank(messagingAppName);
        }

        @JsonIgnore
        @AssertTrue(message = "The preferred contact method needs a matching contact detail")
        public boolean isPreferredContactMethodSatisfied() {
            String method = StringUtils.isBlank(preferredContactMethod) ? ContactPreferenceConstants.DEFAULT_PREFERRED_CONTACT_METHOD : preferredContactMethod;
            return ContactPreferenceValidator.isSatisfied(method, contactEmail, phone, messagingApp);
        }

    }

}
