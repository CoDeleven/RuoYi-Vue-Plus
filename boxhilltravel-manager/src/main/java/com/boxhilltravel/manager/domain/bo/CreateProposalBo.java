package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * {@code POST /boxhilltravel_manager/tm-proposal} (#142 Step 2): creates the proposal header and
 * its first DRAFT version.
 */
@Data
public class CreateProposalBo {

    @NotNull(message = "Enquiry id is required")
    private Long enquiryId;

    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title cannot exceed 200 characters")
    private String title;

}
