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
import jakarta.validation.constraints.Past;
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

    /** FULL | DEPOSIT (#136); blank/null is treated as FULL. The server always re-checks that a
     * requested DEPOSIT plan is actually eligible, ignoring what the client claims. */
    private String paymentPlan;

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

        @Size(max = 20, message = "Title cannot exceed 20 characters")
        private String title;

        /**
         * MALE / FEMALE / OTHER (case-insensitive). Optional; required for the room-share traveller.
         */
        @Pattern(regexp = "(?i)^(MALE|FEMALE|OTHER)$", message = "Gender must be MALE, FEMALE or OTHER")
        private String gender;

        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name cannot exceed 100 characters")
        private String firstName;

        @Size(max = 100, message = "Middle name cannot exceed 100 characters")
        private String middleName;

        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name cannot exceed 100 characters")
        private String lastName;

        private Boolean noMiddleName;

        @NotNull(message = "Date of birth is required")
        @Past(message = "Date of birth must be in the past")
        private LocalDate dateOfBirth;

        @Email(message = "Invalid traveler email")
        @Size(max = 100, message = "Email address cannot exceed 100 characters")
        private String email;

        @Size(max = 30, message = "Phone number cannot exceed 30 characters")
        private String phone;

        @Size(max = 100, message = "Place of birth cannot exceed 100 characters")
        private String placeOfBirth;

        @NotBlank(message = "Nationality is required")
        @Size(max = 100, message = "Nationality cannot exceed 100 characters")
        private String nationality;

        /** Optional at booking time - the customer can add it later, before departure (#55). */
        @Size(max = 30, message = "Passport number cannot exceed 30 characters")
        private String passportNumber;

        /** Optional at booking time, same as {@link #passportNumber} (#55). */
        private LocalDate passportExpiryDate;

        @Size(max = 255, message = "Address cannot exceed 255 characters")
        private String address;

        @Size(max = 100, message = "City cannot exceed 100 characters")
        private String city;

        @Size(max = 100, message = "Region cannot exceed 100 characters")
        private String region;

        @Size(max = 20, message = "Postal code cannot exceed 20 characters")
        private String postalCode;

        @Size(max = 100, message = "Country cannot exceed 100 characters")
        private String country;

    }

}
