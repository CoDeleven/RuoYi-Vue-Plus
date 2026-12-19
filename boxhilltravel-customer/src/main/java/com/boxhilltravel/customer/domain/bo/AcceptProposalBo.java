package com.boxhilltravel.customer.domain.bo;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/** {@code POST /api/v1/tailor-made/proposals/{proposalNo}/accept} (#142 Step 2.4/2.5). */
@Data
public class AcceptProposalBo {

    @NotNull(message = "Version number is required")
    private Integer versionNo;

    @NotNull(message = "Please accept the terms to continue")
    @AssertTrue(message = "Please accept the terms to continue")
    private Boolean termsAccepted;

    @NotBlank(message = "Payment plan is required")
    @Pattern(regexp = "^(FULL|DEPOSIT)$", message = "Invalid payment plan")
    private String paymentPlan;

}
