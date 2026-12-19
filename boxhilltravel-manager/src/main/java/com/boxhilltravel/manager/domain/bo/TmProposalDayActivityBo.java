package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** One row of a proposal day's {@code activities} (#142 Step 2). */
@Data
public class TmProposalDayActivityBo {

    @NotBlank(message = "Activity title is required")
    private String title;

    private String subtitle;

    private String description;

    private String icon;

}
