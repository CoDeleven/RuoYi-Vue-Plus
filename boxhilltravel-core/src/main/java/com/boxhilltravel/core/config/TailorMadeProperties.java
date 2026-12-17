package com.boxhilltravel.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Tailor-made trip settings (#142).
 */
@Data
@ConfigurationProperties(prefix = "boxhilltravel.tailor-made")
public class TailorMadeProperties {

    /** A tailor-made order's payment deadline, in days from conversion/acceptance, instead of
     * the standard 30-minute checkout hold - there is no seat to protect. */
    private int paymentDeadlineDays = 7;

    /** Deposit per traveller for a tailor-made trip; null uses {@code boxhilltravel.deposit.per-person-amount}. */
    private BigDecimal depositPerPerson;

    /** A sent proposal is valid this many days (Step 2). */
    private int proposalValidDays = 14;

}
