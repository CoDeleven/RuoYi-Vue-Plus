package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code PUT /boxhilltravel_manager/tm-proposal/versions/{id}} (#142 Step 2): header fields of a
 * DRAFT version. The day-by-day itinerary is edited separately via the {@code /days} endpoint.
 */
@Data
public class TmProposalVersionHeaderBo {

    private Long basedOnTourId;

    private LocalDate startDate;

    private LocalDate endDate;

    private Integer nights;

    @NotNull(message = "Adult count is required")
    @Min(value = 1, message = "At least one adult is required")
    private Integer adults;

    @Min(value = 0, message = "Children cannot be negative")
    private Integer children = 0;

    @NotNull(message = "Hotel level is required")
    private String hotelLevel;

    @Size(max = 500, message = "Hotel notes cannot exceed 500 characters")
    private String hotelNotes;

    @Size(max = 200, message = "Room arrangement cannot exceed 200 characters")
    private String roomArrangement;

    private String introText;

    private List<String> inclusions;

    private List<String> exclusions;

    @Size(min = 3, max = 10, message = "Invalid currency")
    private String currency = "USD";

    @NotNull(message = "Total price is required")
    @DecimalMin(value = "0.01", message = "Total price must be greater than zero")
    private BigDecimal totalPrice;

    @DecimalMin(value = "0", message = "Non-refundable amount cannot be negative")
    private BigDecimal nonRefundableAmount = BigDecimal.ZERO;

    @Valid
    private List<TmProposalItemBo> nonRefundableItems;

    private String cancellationPolicyCode = "TAILOR_MADE";

    @Min(value = 1, message = "Valid days must be at least 1")
    private Integer validDays;

    @Size(max = 2000, message = "Customer message cannot exceed 2000 characters")
    private String customerMessage;

    @Size(max = 2000, message = "Internal note cannot exceed 2000 characters")
    private String internalNote;

}
