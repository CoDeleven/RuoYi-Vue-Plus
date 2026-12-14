package com.boxhilltravel.core.domain.dto;

import lombok.Data;

/**
 * One month's order count and traveller count, grouped by order create_time.
 */
@Data
public class DashboardOrderMonthDto {

    private String month;

    private Long orders;

    private Long travellers;

}
