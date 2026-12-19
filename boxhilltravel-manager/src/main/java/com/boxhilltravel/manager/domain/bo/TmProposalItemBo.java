package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/** One row of a proposal version's {@code nonRefundableItems} (#142 Step 2). */
@Data
public class TmProposalItemBo {

    @NotBlank(message = "Item label is required")
    private String label;

    @DecimalMin(value = "0", message = "Amount cannot be negative")
    private BigDecimal amount;

}
