package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** {@code PUT /boxhilltravel_manager/tm-proposal/versions/{id}/extend} (#142 Step 2). */
@Data
public class ExtendProposalBo {

    @NotNull(message = "Number of days is required")
    @Min(value = 1, message = "Must extend by at least 1 day")
    private Integer days;

    @NotBlank(message = "A note is required when extending a proposal")
    private String note;

}
