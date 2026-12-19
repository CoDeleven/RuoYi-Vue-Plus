package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * {@code PUT /boxhilltravel_manager/enquiry/{id}/status} (#142).
 */
@Data
public class EnquiryStatusBo {

    @NotBlank(message = "Status is required")
    private String status;

    /** Required when {@code status} is LOST. */
    private String lostReason;

    /** Required when {@code lostReason} is OTHER. */
    @Size(max = 500, message = "Lost note cannot exceed 500 characters")
    private String lostNote;

    @Size(max = 2000, message = "Note cannot exceed 2000 characters")
    private String note;

}
