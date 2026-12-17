package com.boxhilltravel.manager.domain.bo;

import com.boxhilltravel.core.domain.bo.CancellationQuoteBo;
import jakarta.validation.Valid;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/**
 * Staff request to remove one traveller from an order (#137 item 4). This is a cancellation of
 * that traveller's place, not a free change, so the refund follows the existing cancellation
 * policy - same shape as {@link CancellationQuoteBo}, minus the traveller count (always 1 here).
 */
@Data
public class RemoveTravelerBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The US-Eastern calendar date the cancellation request reached the business. Defaults to
     * today (in US Eastern Time) when omitted. */
    private LocalDate requestReceivedDate;

    @Valid
    private List<CancellationQuoteBo.NonRefundableItemBo> nonRefundableItems;

}
