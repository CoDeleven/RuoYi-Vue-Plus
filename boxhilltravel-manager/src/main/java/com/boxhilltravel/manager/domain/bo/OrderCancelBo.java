package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Staff cancellation of an order (#134). {@code refundAmount} is whatever the staff member
 * confirms after reviewing the {@code /cancellationQuote} suggestion (#158) - never calculated
 * automatically here.
 */
@Data
public class OrderCancelBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "A cancellation reason is required")
    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;

    /** Null or omitted means no refund is issued. */
    @DecimalMin(value = "0", inclusive = true, message = "Refund amount cannot be negative")
    private BigDecimal refundAmount;

}
