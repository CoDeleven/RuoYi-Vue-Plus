package com.boxhilltravel.core.domain.dto;

import lombok.Data;

/**
 * One month's count of something (e.g. cancellations).
 */
@Data
public class DashboardCountMonthDto {

    private String month;

    private Long count;

}
