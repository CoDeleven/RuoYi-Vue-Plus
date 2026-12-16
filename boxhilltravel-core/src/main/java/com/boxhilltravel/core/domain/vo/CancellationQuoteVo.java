package com.boxhilltravel.core.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Preview of a cancellation charge/refund (#158): band, charge, cap and the suggested refund.
 * Staff may still enter a different amount on the actual refund, with a reason, if it differs.
 */
@Data
public class CancellationQuoteVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Integer cancellingTravelerCount;

    private LocalDate requestReceivedDate;

    private LocalDate departureDate;

    private long daysBeforeDeparture;

    private int bandPercent;

    private String appliedPolicyCode;

    /** Tour-price charge (band percent of the cancelling travellers' own trip price), before cap. */
    private BigDecimal bandCharge;

    /** Separately priced non-refundable items, charged in full. */
    private BigDecimal nonRefundableTotal;

    private BigDecimal totalChargeBeforeCap;

    /** The charge after the paid-amount cap is applied. */
    private BigDecimal totalCharge;

    private boolean capApplied;

    /** Charge base used for this quote: the cancelling travellers' own trip price, before the cap
     * calculation. An equal split of the order total across all travellers, pending per-traveller
     * single-room-supplement pricing (#68). */
    private BigDecimal chargeBase;

    private BigDecimal amountConsidered;

    private BigDecimal suggestedRefund;

}
