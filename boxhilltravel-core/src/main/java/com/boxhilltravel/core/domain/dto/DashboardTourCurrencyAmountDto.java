package com.boxhilltravel.core.domain.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * One tour's total paid amount in one currency over the top-tours window.
 */
@Data
public class DashboardTourCurrencyAmountDto {

    private Long tourId;

    private String currency;

    private BigDecimal amount;

}
