package com.boxhilltravel.core.domain.dto;

import lombok.Data;

/**
 * One tour's order and traveller count over the top-tours window.
 */
@Data
public class DashboardTopTourCountDto {

    private Long tourId;

    private String tourName;

    private Long orders;

    private Long travellers;

}
