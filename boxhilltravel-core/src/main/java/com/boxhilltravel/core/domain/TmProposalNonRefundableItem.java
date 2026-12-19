package com.boxhilltravel.core.domain;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * One row of {@code holidays_tm_proposal_version.non_refundable_items} (#142 Step 2): a supplier
 * item the proposal marks as non-refundable, paid in full together with the deposit.
 */
@Data
public class TmProposalNonRefundableItem implements Serializable {

    private String label;

    private BigDecimal amount;

}
