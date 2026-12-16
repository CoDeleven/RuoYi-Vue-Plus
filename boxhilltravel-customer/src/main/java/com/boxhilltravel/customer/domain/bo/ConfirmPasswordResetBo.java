package com.boxhilltravel.customer.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Sets a new password using a "forgot password" reset token.
 */
@Data
public class ConfirmPasswordResetBo {

    @NotBlank(message = "Reset token is required")
    private String token;

    @NotBlank(message = "New password cannot be empty")
    @Size(min = 5, max = 30, message = "Password must be between 5 and 30 characters")
    private String newPassword;

}
