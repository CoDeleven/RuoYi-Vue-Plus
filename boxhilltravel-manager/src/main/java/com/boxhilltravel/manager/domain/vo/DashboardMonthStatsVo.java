package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Orders, travellers, revenue and refunds for one calendar month.
 */
@Data
public class DashboardMonthStatsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String month;

    private long orders;

    private long travellers;

    private long cancellations;

    private List<DashboardCurrencyAmountVo> revenue = new ArrayList<>();

    private List<DashboardCurrencyAmountVo> refunds = new ArrayList<>();

}
