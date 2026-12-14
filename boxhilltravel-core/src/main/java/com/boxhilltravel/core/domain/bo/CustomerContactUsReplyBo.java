package com.boxhilltravel.core.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * Staff reply to a customer contact-us message, request body.
 */
@Data
public class CustomerContactUsReplyBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "Reply message is required")
    private String replyBody;

}
