package com.boxhilltravel.core.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Customer order object holidays_order.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("holidays_order")
public class HolidaysOrder extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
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

    /** Cancellation-policy code in force at checkout, e.g. "STD-2026-12-10" (#158). Null on an
     * order placed before policy versioning existed. */
    private String policyCode;

    /** INCOMPLETE | PENDING_CONFIRMATION | CONFIRMED, see {@code TravelerDetailsStatus} (#79). */
    private String travelerStatus;

    private LocalDateTime travelerConfirmedAt;

    /** customer_user_id when the customer confirmed, null when staff locked/unlocked it or the
     * deadline auto-locked it (#79). */
    private Long travelerConfirmedBy;

    /** departureDate minus 30 days; null when there is no departure date yet (#79). */
    private LocalDate travelerLockDeadline;

    // MyBatis-Plus's camelCase-to-column conversion doesn't put an underscore before a digit that
    // follows a letter, so these two need an explicit column name to match the real schema
    // (traveler_reminder_14_sent_at / traveler_reminder_7_sent_at, not ...reminder14... / ...reminder7...).
    @TableField("traveler_reminder_14_sent_at")
    private LocalDateTime travelerReminder14SentAt;

    @TableField("traveler_reminder_7_sent_at")
    private LocalDateTime travelerReminder7SentAt;

    /** FULL | DEPOSIT, see {@code PaymentPlan} (#136). */
    private String paymentPlan;

    /** Amount charged up front on a DEPOSIT-plan order; null on a FULL-plan order. */
    private BigDecimal depositAmount;

    /** totalAmount minus depositAmount on a DEPOSIT-plan order; null on a FULL-plan order. */
    private BigDecimal balanceAmount;

    /** departureDate minus the configured balance-due window; null on a FULL-plan order (#136). */
    private LocalDate balanceDueDate;

    // Explicit column names: MyBatis-Plus's camelCase-to-column conversion doesn't put an
    // underscore before a digit that follows a letter (see the identical bug fixed in
    // travelerReminder14SentAt/travelerReminder7SentAt above).
    @TableField("balance_reminder_14_sent_at")
    private LocalDateTime balanceReminder14SentAt;

    @TableField("balance_reminder_3_sent_at")
    private LocalDateTime balanceReminder3SentAt;

    private LocalDateTime balanceReminderDueSentAt;

    /** Set once the balance passes its due date unpaid, so staff can find it; never auto-cancels
     * the order (#136). */
    private LocalDateTime balanceOverdueNotifiedAt;

    /** STANDARD | TAILOR_MADE, see {@code OrderType} (#142). */
    private String orderType;

    /** The enquiry this order was converted from, for a TAILOR_MADE order (#142). */
    private Long enquiryId;

    /** Sum of supplier items marked non-refundable on a TAILOR_MADE order; always paid in full
     * with the deposit and never part of a suggested refund (#142). Zero on a STANDARD order. */
    private BigDecimal nonRefundableAmount;

    /** The accepted proposal version this order was created from, when converted by a customer's
     * online accept rather than typed in by staff (#142 Step 2). Null for a staff-typed
     * conversion or a STANDARD order. */
    private Long proposalVersionId;

}
