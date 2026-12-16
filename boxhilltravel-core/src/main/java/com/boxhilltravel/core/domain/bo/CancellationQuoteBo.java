package com.boxhilltravel.core.domain.bo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Admin request to preview a cancellation charge (#158). A preview only: nothing is charged,
 * refunded or saved until staff submit the existing refund action with the resulting amount.
 */
@Data
public class CancellationQuoteBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "Number of cancelling travellers is required")
    @Min(value = 1, message = "At least one traveller must be cancelling")
    private Integer cancellingTravelerCount;

    /** The US-Eastern calendar date the written cancellation request reached the business.
     * Defaults to today (in US Eastern Time) when omitted. */
    private LocalDate requestReceivedDate;

    /** Separately priced items with their own disclosed non-refundable terms (e.g. flights),
     * for the cancelling travellers only. Charged in full, not banded. */
    @Valid
    private List<NonRefundableItemBo> nonRefundableItems;

    @Data
    public static class NonRefundableItemBo implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        private String label;

        @NotNull(message = "Non-refundable item amount is required")
        private BigDecimal amount;

    }

}
