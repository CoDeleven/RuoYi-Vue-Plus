package com.boxhilltravel.customer.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * Checkout price quote.
 */
@Data
public class CheckoutQuoteVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String currency;

    private BigDecimal unitPrice;

    private BigDecimal tourAmount;

    /**
     * Number of single rooms priced in this quote.
     */
    private Integer singleRooms;

    /**
     * True when one traveller will share a room (guaranteed same-gender match, no extra cost).
     */
    private Boolean roomShare;

    /**
     * Single supplement per single room.
     */
    private BigDecimal singleSupplement;

    /**
     * singleRooms x singleSupplement.
     */
    private BigDecimal singleSupplementAmount;

    private BigDecimal extrasAmount;

    private BigDecimal totalAmount;

    private Boolean taxesIncluded;

    private List<QuoteLineItemVo> lineItems;

    /** The cancellation policy this booking would be charged under, e.g. "STD-2026-12-10" (#33). */
    private String cancellationPolicyCode;

}
