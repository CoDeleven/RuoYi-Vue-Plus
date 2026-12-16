package com.boxhilltravel.core.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * One month's total amount in one currency (e.g. revenue or refunds).
 */
@Data
public class DashboardCurrencyMonthDto {

    private String month;

    private String currency;

    private BigDecimal amount;

}
