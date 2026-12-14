package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * An amount in one currency.
 */
@Data
public class DashboardCurrencyAmountVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String currency;

    private BigDecimal amount;

    public DashboardCurrencyAmountVo() {
    }

    public DashboardCurrencyAmountVo(String currency, BigDecimal amount) {
        this.currency = currency;
        this.amount = amount;
    }

}
