package com.boxhilltravel.manager.domain.bo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * One day sent as part of {@code PUT /boxhilltravel_manager/tm-proposal/versions/{id}/days}
 * (#142 Step 2). The {@code id} field is optional: it is accepted so a future editor can send it
 * back, but this endpoint always replaces the full day list rather than diffing by id.
 */
@Data
public class TmProposalDayBo {

    private Long id;

    @NotNull(message = "Day number is required")
    @Min(value = 1, message = "Day number must be at least 1")
    private Integer dayNumber;

    private LocalDate dayDate;

    @NotBlank(message = "Day title is required")
    private String title;

    private String description;

    private Long fromDestinationId;

    private Long toDestinationId;

    private String meals;

    private String hotelName;

    private String hotelLevel;

    @Valid
    private List<TmProposalDayActivityBo> activities;

    private String imageUrl;

    private Integer sortOrder;

}
