package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** {@code PUT /boxhilltravel_manager/tm-proposal/{id}/withdraw} (#142 Step 2). */
@Data
public class WithdrawProposalBo {

    @NotBlank(message = "A note is required to withdraw a proposal")
    private String note;

}
