package com.boxhilltravel.customer.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.mail.core.MailBuilder;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends the password-reset email asynchronously, so the SMTP round trip never makes the
 * "request a reset" response slower for a known email than for an unknown one (the DB lookup
 * that precedes this is already the same either way: a handful of local queries vs none).
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class CustomerPasswordResetMailer {

    @Async
    public void sendResetEmail(String email, String link, long expiryMinutes) {
        try {
            MailBuilder.of().to(email).subject("Reset your BoxHillTravel password").html(
                "<p>We received a request to reset your BoxHillTravel password.</p>"
                    + "<p><a href=\"" + link + "\">Reset your password</a></p>"
                    + "<p>This link expires in " + expiryMinutes + " minutes. "
                    + "If you didn't request this, you can ignore this email.</p>"
            ).send();
        } catch (Exception e) {
            log.warn("Failed to send password-reset email", e);
        }
    }

}
