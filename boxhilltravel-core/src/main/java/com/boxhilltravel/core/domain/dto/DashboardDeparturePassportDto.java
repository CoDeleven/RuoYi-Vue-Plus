package com.boxhilltravel.core.domain.dto;

import lombok.Data;

/**
 * One departure's count of active orders with an incomplete passport.
 */
@Data
public class DashboardDeparturePassportDto {

    private Long departureId;

    private Long incompleteCount;

}
