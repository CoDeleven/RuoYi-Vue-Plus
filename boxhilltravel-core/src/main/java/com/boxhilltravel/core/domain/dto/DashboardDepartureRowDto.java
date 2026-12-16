package com.boxhilltravel.core.domain.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * One upcoming departure, from holidays_departure joined to its tour name.
 */
@Data
public class DashboardDepartureRowDto {

    private Long departureId;

    private Long tourId;

    private String tourName;

    private LocalDate departureDate;

    private LocalDate returnDate;

    private Long maxCapacity;

    private Long minCapacity;

    private Long bookedCount;

    private Long availableCount;

}
