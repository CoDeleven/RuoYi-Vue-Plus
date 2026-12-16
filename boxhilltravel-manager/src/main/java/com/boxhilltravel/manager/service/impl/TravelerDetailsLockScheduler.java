package com.boxhilltravel.manager.service.impl;

import com.boxhilltravel.manager.service.IHolidaysOrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Reminds customers to confirm their travellers' details before the deadline, then auto-locks
 * any order that misses it (#79).
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class TravelerDetailsLockScheduler {

    private final IHolidaysOrderService holidaysOrderService;

    @Value("${holidays.traveler-lock.first-reminder-days:14}")
    private int firstReminderDays;

    @Value("${holidays.traveler-lock.second-reminder-days:7}")
    private int secondReminderDays;

    @Scheduled(cron = "${holidays.traveler-lock.reminder-cron:0 0 8 * * ?}")
    public void sendReminders() {
        try {
            int sent = holidaysOrderService.sendTravelerLockReminders(firstReminderDays, secondReminderDays);
            if (sent > 0) {
                log.info("Sent {} traveller-details-lock reminder email(s)", sent);
            }
        } catch (Exception ex) {
            log.error("Traveller-details-lock reminder run failed", ex);
        }
    }

    @Scheduled(cron = "${holidays.traveler-lock.auto-lock-cron:0 30 2 * * ?}")
    public void autoLock() {
        try {
            int locked = holidaysOrderService.autoLockOverdueTravelerDetails();
            if (locked > 0) {
                log.info("Auto-locked traveller details on {} order(s) past their deadline", locked);
            }
        } catch (Exception ex) {
            log.error("Traveller-details auto-lock run failed", ex);
        }
    }

}
