package com.boxhilltravel.manager.service.impl;

import com.boxhilltravel.manager.service.ITmProposalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Reminds customers before a sent proposal expires, then marks it EXPIRED afterwards without
 * touching the enquiry's own status - staff follow up from there (#142 Step 2.6).
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class TmProposalScheduler {

    private final ITmProposalService proposalService;

    @Value("${holidays.tailor-made.proposal-reminder-days:3}")
    private int reminderDaysBeforeExpiry;

    @Scheduled(cron = "${holidays.tailor-made.proposal-reminder-cron:0 0 9 * * ?}")
    public void sendExpiryReminders() {
        try {
            int sent = proposalService.sendExpiryReminders(reminderDaysBeforeExpiry);
            if (sent > 0) {
                log.info("Sent {} tailor-made proposal expiry reminder(s)", sent);
            }
        } catch (Exception ex) {
            log.error("Proposal expiry reminder run failed", ex);
        }
    }

    @Scheduled(cron = "${holidays.tailor-made.proposal-expire-cron:0 0 * * * ?}")
    public void expireOverdueProposals() {
        try {
            int expired = proposalService.expireOverdueProposals();
            if (expired > 0) {
                log.info("Expired {} tailor-made proposal version(s)", expired);
            }
        } catch (Exception ex) {
            log.error("Proposal expiry run failed", ex);
        }
    }

}
