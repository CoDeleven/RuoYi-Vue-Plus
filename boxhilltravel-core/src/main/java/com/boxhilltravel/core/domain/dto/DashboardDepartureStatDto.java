package com.boxhilltravel.core.domain.dto;

import lombok.Data;

/**
 * One departure's paid-booking count and traveller count (active orders only).
 */
@Data
public class DashboardDepartureStatDto {

    private Long departureId;

    private Long orders;

    private Long paidTravellers;

}
