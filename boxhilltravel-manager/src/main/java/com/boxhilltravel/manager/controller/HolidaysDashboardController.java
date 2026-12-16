package com.boxhilltravel.manager.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.boxhilltravel.manager.domain.vo.DashboardSummaryVo;
import com.boxhilltravel.manager.service.IHolidaysDashboardService;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.R;
import org.dromara.common.web.core.BaseController;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin home "Business overview" summary controller. See issue #145.
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/boxhilltravel_manager/dashboard")
public class HolidaysDashboardController extends BaseController {

    private final IHolidaysDashboardService dashboardService;

    @SaCheckPermission("boxhilltravel_manager:dashboard:summary")
    @GetMapping("/summary")
    public R<DashboardSummaryVo> summary(@RequestParam(required = false) Integer departureDays,
                                          @RequestParam(required = false) Integer topToursLimit) {
        return R.ok(dashboardService.summary(departureDays, topToursLimit));
    }

}
