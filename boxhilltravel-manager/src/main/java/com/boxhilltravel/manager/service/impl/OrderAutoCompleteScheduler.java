package com.boxhilltravel.manager.service.impl;

import com.boxhilltravel.manager.service.IHolidaysOrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Completes orders once the trip is over, so reviews become possible without a staff click
 * (#152 B5).
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class OrderAutoCompleteScheduler {

    private final IHolidaysOrderService holidaysOrderService;

    @Value("${holidays.order.auto-complete-days-after-return:2}")
    private int daysAfterReturn;

    @Scheduled(cron = "${holidays.order.auto-complete-cron:0 30 2 * * ?}")
    public void autoComplete() {
        try {
            int completed = holidaysOrderService.autoCompleteEligibleOrders(daysAfterReturn);
            if (completed > 0) {
                log.info("Auto-completed {} order(s) whose return date was more than {} day(s) ago",
                    completed, daysAfterReturn);
            }
        } catch (Exception ex) {
            log.error("Order auto-complete run failed", ex);
        }
    }

}
