package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * One tour's bookings over the last 12 months.
 */
@Data
public class DashboardTopTourVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long tourId;

    private String tourName;

    private long orders;

    private long travellers;

    private List<DashboardCurrencyAmountVo> revenue = new ArrayList<>();

}
