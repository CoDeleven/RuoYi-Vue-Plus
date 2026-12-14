package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * One upcoming departure with its booking state and the flags the admin home page highlights.
 */
@Data
public class DashboardUpcomingDepartureVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long departureId;

    private Long tourId;

    private String tourName;

    private LocalDate departureDate;

    private LocalDate returnDate;

    private Long maxCapacity;

    private Long minCapacity;

    private Long bookedCount;

    private Long availableCount;

    private long paidTravellers;

    private long orders;

    private boolean nearlyFull;

    private boolean full;

    private boolean lowNumbers;

    private long passportsIncomplete;

}
