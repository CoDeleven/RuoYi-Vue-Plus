package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.HolidaysOrder;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Order view object holidays_order.
 */
@Data
@AutoMapper(target = HolidaysOrder.class)
public class HolidaysOrderVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String orderNo;

    private Long customerUserId;

    private String customerUsername;

    private String customerEmail;

    private Long tourId;

    private String tourCode;

    private String tourName;

    private String tourCoverImage;

    private Long departureId;

    private LocalDate departureDate;

    private LocalDate returnDate;

    private Integer travelerCount;

    /**
     * Number of single rooms booked (0..travelerCount). Each one is charged the tour's single supplement.
     */
    private Integer singleRooms;

    /**
     * True when an odd traveller is left after single rooms; BoxHillTravel guarantees a same-gender
     * twin-share match at no extra cost. Computed server-side.
     */
    private Boolean roomShare;

    private String currency;

    private BigDecimal unitPrice;

    private BigDecimal tourAmount;

    /**
     * Single supplement per single room, snapshotted from the tour at booking time.
     */
    private BigDecimal singleSupplement;

    /**
     * singleRooms x singleSupplement.
     */
    private BigDecimal singleSupplementAmount;

    private BigDecimal extrasAmount;

    private BigDecimal totalAmount;

    private BigDecimal paidAmount;

    private BigDecimal refundedAmount;

    private LocalDateTime paymentDeadline;

    private Integer status;

    private String contactName;

    private String contactEmail;

    private String contactPhone;

    private String contactAddress;

    private String contactCity;

    private String contactRegion;

    private String contactPostalCode;

    private String contactCountry;

    private String contactMessagingApp;

    private String contactMessagingAppName;

    private String contactMessagingId;

    private String contactPreferredMethod;

    private String contactBestTime;

    private Boolean termsAccepted;

    private String remark;

    /** Internal note for staff only; never shown to the customer (#134). */
    private String staffRemark;

    private String policyCode;

    /** INCOMPLETE | PENDING_CONFIRMATION | CONFIRMED, see {@code TravelerDetailsStatus} (#79). */
    private String travelerStatus;

    private LocalDateTime travelerConfirmedAt;

    private Long travelerConfirmedBy;

    private LocalDate travelerLockDeadline;

    /** FULL | DEPOSIT, see {@code PaymentPlan} (#136). */
    private String paymentPlan;

    private BigDecimal depositAmount;

    private BigDecimal balanceAmount;

    private LocalDate balanceDueDate;

    private LocalDateTime balanceOverdueNotifiedAt;

    /** STANDARD | TAILOR_MADE (#142). */
    private String orderType;

    /** The enquiry this order was converted from, for a TAILOR_MADE order (#142). */
    private Long enquiryId;

    private BigDecimal nonRefundableAmount;

    private LocalDateTime createTime;

    /** True when every traveller has a passport number and expiry date on file. Only set on the
     * list view; null on the single-order detail view (#134). */
    private Boolean passportComplete;

    private List<HolidaysOrderTravelerVo> travelers;

    private List<HolidaysOrderExtraVo> extras;

    /** The most recent payment (the balance, once a deposit has been paid) (#136). */
    private HolidaysOrderPaymentVo payment;

    /** Every payment on this order, oldest first - one row on a FULL-plan order, up to two
     * (deposit, then balance) on a DEPOSIT-plan order (#136). */
    private List<HolidaysOrderPaymentVo> payments;

    private List<HolidaysOrderRefundVo> refunds;

    /** Customer-safe booking-change history, newest first (#227). Only set on the customer-facing
     * order detail view; null on the admin view, which has its own full {@code HolidaysOrderEventVo}
     * history via a separate endpoint. */
    private List<CustomerSafeOrderEventVo> changeHistory;

}
