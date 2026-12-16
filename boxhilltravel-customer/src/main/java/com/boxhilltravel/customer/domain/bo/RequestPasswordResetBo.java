package com.boxhilltravel.customer.domain.bo;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * "Forgot password" request.
 */
@Data
public class RequestPasswordResetBo {

    @NotBlank(message = "Email address is required")
    @Email(message = "Invalid email address")
    private String email;

    /**
     * Cloudflare Turnstile token from the form; only checked, never stored
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String turnstileToken;

}
