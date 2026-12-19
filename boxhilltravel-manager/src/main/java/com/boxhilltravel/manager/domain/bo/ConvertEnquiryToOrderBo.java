package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * {@code POST /boxhilltravel_manager/enquiry/{id}/convert-to-order} (#142 1.5). Step 1: staff
 * type every field in directly, priced by email/WhatsApp. Step 2 will fill this from an accepted
 * proposal instead.
 */
@Data
public class ConvertEnquiryToOrderBo {

    /** Required unless it can be resolved from {@code contactEmail} against an existing account. */
    private Long customerUserId;

    @NotBlank(message = "Trip title is required")
    @Size(max = 200, message = "Trip title cannot exceed 200 characters")
    private String tripTitle;

    private Long tourId;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    @NotNull(message = "Traveller count is required")
    @Min(value = 1, message = "Traveller count must be at least 1")
    private Integer travelerCount;

    @NotBlank(message = "Currency is required")
    @Size(min = 3, max = 10, message = "Invalid currency")
    private String currency;

    @NotNull(message = "Total amount is required")
    @DecimalMin(value = "0.01", message = "Total amount must be greater than zero")
    private BigDecimal totalAmount;

    @DecimalMin(value = "0", message = "Non-refundable amount cannot be negative")
    private BigDecimal nonRefundableAmount = BigDecimal.ZERO;

    @NotBlank(message = "Payment plan is required")
    @Pattern(regexp = "^(FULL|DEPOSIT)$", message = "Invalid payment plan")
    private String paymentPlan;

    /** Days from conversion until the payment deadline; null uses the configured default (#142). */
    @Min(value = 1, message = "Payment deadline days must be at least 1")
    private Integer paymentDeadlineDays;

    @NotBlank(message = "Contact name is required")
    @Size(max = 100, message = "Contact name cannot exceed 100 characters")
    private String contactName;

    @NotBlank(message = "Contact email is required")
    @Size(max = 100, message = "Contact email cannot exceed 100 characters")
    private String contactEmail;

    @Size(max = 30, message = "Contact phone cannot exceed 30 characters")
    private String contactPhone;

    @Size(max = 2000, message = "Remark cannot exceed 2000 characters")
    private String remark;

}
