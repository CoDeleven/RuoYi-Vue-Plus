package com.boxhilltravel.customer.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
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

    /** False when the departure is too close for a deposit to make sense (the balance would
     * already be overdue); the customer must pay in full (#136). */
    private Boolean depositEligible;

    /** Deposit per traveller used for this quote (tour override or the configured default). */
    private BigDecimal depositPerPersonAmount;

    /** travelerCount x depositPerPersonAmount, capped at totalAmount. Only meaningful when
     * depositEligible is true. */
    private BigDecimal depositAmount;

    /** totalAmount minus depositAmount. Only meaningful when depositEligible is true. */
    private BigDecimal balanceAmount;

    /** When the balance would be due if the deposit option is chosen. */
    private LocalDate balanceDueDate;

}
