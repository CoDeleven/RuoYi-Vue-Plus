package com.boxhilltravel.customer.domain.bo;

import com.boxhilltravel.core.constant.ContactPreferenceConstants;
import com.boxhilltravel.core.utils.ContactPreferenceValidator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.core.utils.StringUtils;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/**
 * Create order request.
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CreateOrderBo extends CheckoutQuoteBo {

    @Serial
    private static final long serialVersionUID = 1L;

    @Valid
    @NotNull(message = "Contact is required")
    private ContactBo contact;

    @Valid
    @NotEmpty(message = "Traveler information is required")
    private List<TravelerBo> travelers;

    @NotNull(message = "Terms must be accepted")
    private Boolean termsAccepted;

    private String remark;

    @Data
    public static class ContactBo implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        @NotBlank(message = "Contact name is required")
        private String name;

        @NotBlank(message = "Contact email is required")
        @Email(message = "Invalid contact email")
        private String email;

        @NotBlank(message = "Contact phone is required")
        private String phone;

        private String address;

        private String city;

        private String region;

        private String postalCode;

        private String country;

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
            return ContactPreferenceValidator.isSatisfied(method, email, phone, messagingApp);
        }

    }

    @Data
    public static class TravelerBo implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private Boolean primaryTraveler;

        private String title;

        @NotBlank(message = "First name is required")
        private String firstName;

        private String middleName;

        @NotBlank(message = "Last name is required")
        private String lastName;

        private Boolean noMiddleName;

        @NotNull(message = "Date of birth is required")
        private LocalDate dateOfBirth;

        @Email(message = "Invalid traveler email")
        private String email;

        private String phone;

        private String placeOfBirth;

        @NotBlank(message = "Nationality is required")
        private String nationality;

        @NotBlank(message = "Passport number is required")
        private String passportNumber;

        @NotNull(message = "Passport expiry date is required")
        private LocalDate passportExpiryDate;

        private String address;

        private String city;

        private String region;

        private String postalCode;

        private String country;

    }

}
