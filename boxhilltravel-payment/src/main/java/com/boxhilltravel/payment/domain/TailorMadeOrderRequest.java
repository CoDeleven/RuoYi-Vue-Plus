package com.boxhilltravel.payment.domain;

import lombok.Data;
import org.dromara.system.domain.SysUser;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Everything {@link com.boxhilltravel.payment.service.TailorMadeOrderFactory} needs to create a
 * {@code TAILOR_MADE} order (#142), already validated and resolved by the caller:
 * {@code EnquiryServiceImpl.convertToOrder} (staff types it in) or the customer-facing proposal
 * accept flow (Step 2, filled from the accepted version). The factory does not resolve the
 * customer account or compute the payment deadline itself, since those rules differ between the
 * two callers.
 */
@Data
public class TailorMadeOrderRequest {

    private Long enquiryId;

    /** Set only when created from an accepted proposal version (Step 2); null for a staff-typed
     * conversion. */
    private Long proposalVersionId;

    private SysUser customer;

    private Long tourId;

    private String tripTitle;

    private LocalDate startDate;

    private LocalDate endDate;

    private int travelerCount;

    private String currency;

    private BigDecimal totalAmount;

    private BigDecimal nonRefundableAmount;

    /** FULL | DEPOSIT, see {@code PaymentPlan}. */
    private String paymentPlanRequested;

    /** Pre-computed by the caller: staff conversion uses {@code now + paymentDeadlineDays};
     * proposal accept uses {@code min(now + paymentDeadlineDays, proposal valid_until)}. */
    private LocalDateTime paymentDeadline;

    private String contactName;

    private String contactEmail;

    private String contactPhone;

    private String remark;

    /** True only when the customer has just accepted online (Step 2); false for a staff-typed
     * conversion, matching the existing terms_accepted semantics on a STANDARD order. */
    private boolean termsAccepted;

}
