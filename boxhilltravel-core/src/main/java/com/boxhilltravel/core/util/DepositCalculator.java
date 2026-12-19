package com.boxhilltravel.core.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Pure deposit/balance math (#136): no database or side effects, shared by the checkout quote
 * and order creation so both agree on whether a deposit is offered and, if so, its split.
 */
public final class DepositCalculator {

    private DepositCalculator() {
    }

    /**
     * @param travelerCount                 travellers on the booking
     * @param totalAmount                   the order's total price
     * @param perPersonAmount               deposit per traveller (tour override or the configured default)
     * @param departureDate                 the booking's departure date, or null if unknown
     * @param today                         the current date
     * @param balanceDueDaysBeforeDeparture the configured balance-due window
     */
    public static Result calculate(int travelerCount, BigDecimal totalAmount, BigDecimal perPersonAmount,
                                    LocalDate departureDate, LocalDate today, int balanceDueDaysBeforeDeparture) {
        BigDecimal total = totalAmount == null ? BigDecimal.ZERO : totalAmount;
        BigDecimal perPerson = perPersonAmount == null ? BigDecimal.ZERO : perPersonAmount;
        BigDecimal deposit = perPerson.multiply(BigDecimal.valueOf(Math.max(travelerCount, 0)))
            .setScale(2, RoundingMode.HALF_UP);
        // Booking too close to departure: the balance would already be overdue the moment it was
        // charged, so only a full payment is offered.
        boolean withinDateWindow = departureDate != null
            && departureDate.minusDays(balanceDueDaysBeforeDeparture).isAfter(today);
        // The deposit would cover the whole order: nothing is left to defer, so take it in full
        // rather than offering a "deposit" with no balance (owner decision, #136).
        boolean eligible = withinDateWindow && deposit.signum() > 0 && deposit.compareTo(total) < 0;
        if (!eligible) {
            return new Result(false, perPerson, null, null, null);
        }
        LocalDate dueDate = departureDate.minusDays(balanceDueDaysBeforeDeparture);
        return new Result(true, perPerson, deposit, total.subtract(deposit), dueDate);
    }

    public record Result(boolean eligible, BigDecimal depositPerPersonAmount, BigDecimal depositAmount,
                          BigDecimal balanceAmount, LocalDate balanceDueDate) {
    }

    /**
     * The configured default deposit amount ({@code boxhilltravel.deposit.per-person-amount}) is
     * denominated in USD (owner rule, #136) and is applied as a literal number in whatever
     * currency the order happens to be, with no conversion. That's only correct when the order
     * actually is in USD. A tour-specific override is assumed to have been set by staff in that
     * tour's own currency on purpose, so it's always trusted (#230).
     *
     * @param hasTourSpecificDepositOverride true if the tour has its own deposit-per-person value
     * @param currency                       the order/tour's currency
     * @return false if offering the configured default here would silently charge the wrong amount
     */
    public static boolean canOfferDeposit(boolean hasTourSpecificDepositOverride, String currency) {
        return hasTourSpecificDepositOverride || "USD".equalsIgnoreCase(currency);
    }

}
