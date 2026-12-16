package com.boxhilltravel.customer.domain.bo;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.dromara.common.core.utils.StringUtils;

import java.io.Serial;
import java.io.Serializable;

/**
 * "Email me this itinerary" request on a tour page.
 */
@Data
public class EmailItineraryBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Size(max = 100, message = "Full name cannot exceed 100 characters")
    private String fullName;

    @NotBlank(message = "Email address is required")
    @Email(message = "Invalid email address")
    @Size(max = 100, message = "Email address cannot exceed 100 characters")
    private String emailAddress;

    /**
     * Cloudflare Turnstile token from the form; only checked, never stored
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String turnstileToken;

    public void setEmailAddress(String emailAddress) {
        this.emailAddress = StringUtils.trim(emailAddress);
    }

    public void setFullName(String fullName) {
        this.fullName = StringUtils.trim(fullName);
    }

}
