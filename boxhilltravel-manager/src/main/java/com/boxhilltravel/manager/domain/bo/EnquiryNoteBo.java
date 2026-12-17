package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * {@code POST /boxhilltravel_manager/enquiry/{id}/notes} (#142).
 */
@Data
public class EnquiryNoteBo {

    @Pattern(regexp = "^(NOTE|CALL|EMAIL|WHATSAPP)$", message = "Invalid note type")
    private String noteType = "NOTE";

    @NotBlank(message = "Note content is required")
    @Size(max = 2000, message = "Note content cannot exceed 2000 characters")
    private String content;

}
