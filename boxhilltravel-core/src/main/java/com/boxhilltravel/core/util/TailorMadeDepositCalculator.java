package com.boxhilltravel.core.util;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Pure amount-due-now math for a tailor-made order (#142): on top of the standard per-traveller
 * deposit math in {@link DepositCalculator}, any non-refundable supplier items must be paid in
 * full together with the deposit.
 */
public final class TailorMadeDepositCalculator {

    private TailorMadeDepositCalculator() {
    }

    /**
     * @param travelerCount                 travellers on the trip
     * @param totalAmount                   the trip's total price
     * @param nonRefundableAmount           sum of supplier items marked non-refundable; always paid in full now
     * @param depositPerPerson              tailor-made override, or the global default
     * @param departureDate                 the trip's start date, or null if unknown
     * @param today                         the current date
     * @param balanceDueDaysBeforeDeparture the configured balance-due window (same as #136)
     */
    public static Result calculate(int travelerCount, BigDecimal totalAmount, BigDecimal nonRefundableAmount,
                                    BigDecimal depositPerPerson, LocalDate departureDate, LocalDate today,
                                    int balanceDueDaysBeforeDeparture) {
        BigDecimal total = totalAmount == null ? BigDecimal.ZERO : totalAmount;
        BigDecimal nonRefundable = nonRefundableAmount == null ? BigDecimal.ZERO : nonRefundableAmount;
        DepositCalculator.Result base = DepositCalculator.calculate(travelerCount, total, depositPerPerson,
            departureDate, today, balanceDueDaysBeforeDeparture);
        if (!base.eligible()) {
            return new Result(false, total, null, null);
        }
        BigDecimal depositNow = base.depositAmount().add(nonRefundable).min(total);
        // The deposit (plus non-refundable items) would cover the whole trip: nothing is left to
        // defer, so charge the full amount rather than offering a "deposit" with no balance,
        // matching the same owner decision as the standard per-traveller deposit (#136).
        if (depositNow.compareTo(total) >= 0) {
            return new Result(false, total, null, null);
        }
        return new Result(true, depositNow, total.subtract(depositNow), base.balanceDueDate());
    }

    public record Result(boolean depositAllowed, BigDecimal depositNow, BigDecimal balance, LocalDate balanceDueDate) {
    }

}
