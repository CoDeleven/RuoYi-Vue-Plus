package com.boxhilltravel.manager.service.impl;

import com.boxhilltravel.manager.service.IHolidaysOrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Reminds customers on a deposit plan to pay their balance before its due date, then flags (but
 * never auto-cancels) any order whose balance is overdue (#136).
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class DepositBalanceScheduler {

    private final IHolidaysOrderService holidaysOrderService;

    @Value("${holidays.deposit.first-reminder-days:14}")
    private int firstReminderDays;

    @Value("${holidays.deposit.second-reminder-days:3}")
    private int secondReminderDays;

    @Scheduled(cron = "${holidays.deposit.reminder-cron:0 0 9 * * ?}")
    public void sendReminders() {
        try {
            int sent = holidaysOrderService.sendBalanceReminders(firstReminderDays, secondReminderDays);
            if (sent > 0) {
                log.info("Sent {} balance-payment reminder email(s)", sent);
            }
        } catch (Exception ex) {
            log.error("Balance-payment reminder run failed", ex);
        }
    }

    @Scheduled(cron = "${holidays.deposit.overdue-flag-cron:0 30 2 * * ?}")
    public void flagOverdue() {
        try {
            int flagged = holidaysOrderService.flagOverdueBalances();
            if (flagged > 0) {
                log.info("Flagged {} order(s) with an overdue balance", flagged);
            }
        } catch (Exception ex) {
            log.error("Overdue-balance flagging run failed", ex);
        }
    }

}
