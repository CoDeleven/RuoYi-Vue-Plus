package com.boxhilltravel.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Deposit/balance payment settings (#136).
 */
@Data
@ConfigurationProperties(prefix = "boxhilltravel.deposit")
public class DepositProperties {

    /**
     * Default deposit per traveller, used when a tour has no override. Currently interpreted
     * in the order's own currency - the owner specified "USD 500", but converting it into every
     * tour's priced currency would need a live FX rate feed this project does not have.
     */
    private BigDecimal perPersonAmount = BigDecimal.valueOf(500);

    /**
     * The balance is due this many days before departure, and a booking made within that many
     * days of departure is never offered the deposit option (there would be no time left to pay
     * the balance).
     */
    private int balanceDueDaysBeforeDeparture = 60;

}
