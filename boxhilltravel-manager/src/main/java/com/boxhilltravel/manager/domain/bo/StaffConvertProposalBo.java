package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * {@code POST /boxhilltravel_manager/tm-proposal/versions/{id}/convert-to-order} (#142 Step 2):
 * the customer accepted by phone/WhatsApp, so staff convert on their behalf. Same order-creation
 * logic as the customer's own online accept, except {@code acceptedByUserId} stays null and a
 * note records who accepted it and how.
 */
@Data
public class StaffConvertProposalBo {

    @NotBlank(message = "Payment plan is required")
    @Pattern(regexp = "^(FULL|DEPOSIT)$", message = "Invalid payment plan")
    private String paymentPlan;

    @NotBlank(message = "A note is required (who accepted, and how)")
    private String note;

}
