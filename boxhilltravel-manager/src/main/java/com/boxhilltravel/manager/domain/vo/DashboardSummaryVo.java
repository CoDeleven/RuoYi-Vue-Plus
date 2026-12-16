package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Admin home "Business overview" summary. See issue #145.
 */
@Data
public class DashboardSummaryVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private LocalDateTime generatedAt;

    private String timezone;

    private DashboardTodosVo todos;

    private DashboardMonthStatsVo thisMonth;

    private DashboardMonthStatsVo lastMonth;

    private List<DashboardMonthStatsVo> monthly = new ArrayList<>();

    private List<DashboardTopTourVo> topTours = new ArrayList<>();

    private List<DashboardUpcomingDepartureVo> upcomingDepartures = new ArrayList<>();

}
