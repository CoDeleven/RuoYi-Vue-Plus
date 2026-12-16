package com.boxhilltravel.manager.service;

import com.boxhilltravel.manager.domain.vo.DashboardSummaryVo;

/**
 * Admin home "Business overview" summary service. See issue #145.
 */
public interface IHolidaysDashboardService {

    DashboardSummaryVo summary(Integer departureDays, Integer topToursLimit);

}
