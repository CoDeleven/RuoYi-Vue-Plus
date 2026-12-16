package com.boxhilltravel.core.util;

import com.boxhilltravel.core.domain.cancellation.CancellationPolicy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * Pure cancellation-charge math (#158): no database or side effects, so every boundary and
 * worked example in the issue can be covered by a plain unit test.
 */
public final class CancellationChargeCalculator {

    /** The written request's date is always read in US Eastern Time, regardless of where the
     * server or its database run. */
    public static final ZoneId REQUEST_TIME_ZONE = ZoneId.of("America/New_York");

    private CancellationChargeCalculator() {
    }

    /** Whole days between the request (read in {@link #REQUEST_TIME_ZONE}) and departure.
     * A request on the departure day is 0; a request after departure (no-show) is negative,
     * which every {@link CancellationPolicy} band table treats the same as 0. */
    public static long daysBeforeDeparture(LocalDate departureDate, ZonedDateTime requestReceivedAt) {
        return daysBeforeDeparture(departureDate, requestReceivedAt.withZoneSameInstant(REQUEST_TIME_ZONE).toLocalDate());
    }

    /** Overload for a request date already known as a US-Eastern calendar date (e.g. staff
     * picking a date in the admin, with no time-of-day or zone ambiguity to resolve). */
    public static long daysBeforeDeparture(LocalDate departureDate, LocalDate requestReceivedDateEt) {
        return departureDate.toEpochDay() - requestReceivedDateEt.toEpochDay();
    }

    /**
     * @param chargeBase        the cancelling traveller's trip price including their single-room
     *                          supplement, after any discount; excludes separately priced items
     * @param amountPaid        total already paid for this traveller (tour price + non-refundable
     *                          items), used only to cap the charge
     * @param nonRefundableItems separately priced items with their own disclosed non-refundable
     *                          terms (e.g. flights); charged in full, not banded
     * @param daysBeforeDeparture as computed by {@link #daysBeforeDeparture}
     * @param orderPolicyCode   the policy code stored on the order at checkout, or {@code null}
     *                          for an order placed before policy versioning existed
     */
    public static Result calculate(BigDecimal chargeBase, BigDecimal amountPaid, List<NonRefundableItem> nonRefundableItems,
                                    long daysBeforeDeparture, String orderPolicyCode) {
        CancellationPolicy appliedPolicy = CancellationPolicy.current();
        int percent = appliedPolicy.percentFor(daysBeforeDeparture);
        BigDecimal bandCharge = money(chargeBase).multiply(BigDecimal.valueOf(percent))
            .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        // Orders on an older policy use whichever table gives the lower charge. Every band in
        // the current table is already <= the band it replaced, so this only ever matters for
        // an order that predates STD_2026_12_10 - never for a new one.
        CancellationPolicy storedPolicy = CancellationPolicy.fromCode(orderPolicyCode);
        if (storedPolicy != CancellationPolicy.current()) {
            int previousPercent = storedPolicy.percentFor(daysBeforeDeparture);
            BigDecimal previousCharge = money(chargeBase).multiply(BigDecimal.valueOf(previousPercent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            if (previousCharge.compareTo(bandCharge) < 0) {
                appliedPolicy = storedPolicy;
                percent = previousPercent;
                bandCharge = previousCharge;
            }
        }

        BigDecimal nonRefundableTotal = nonRefundableItems == null ? BigDecimal.ZERO : nonRefundableItems.stream()
            .map(item -> money(item.amount()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalChargeBeforeCap = bandCharge.add(nonRefundableTotal);
        BigDecimal paid = money(amountPaid);
        boolean capApplied = totalChargeBeforeCap.compareTo(paid) > 0;
        BigDecimal totalCharge = capApplied ? paid : totalChargeBeforeCap;
        BigDecimal suggestedRefund = paid.subtract(totalCharge).max(BigDecimal.ZERO);

        return new Result(daysBeforeDeparture, percent, appliedPolicy.code(), bandCharge, nonRefundableTotal,
            totalChargeBeforeCap, totalCharge, capApplied, suggestedRefund);
    }

    private static BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    public record NonRefundableItem(String label, BigDecimal amount) {
    }

    public record Result(long daysBeforeDeparture, int bandPercent, String appliedPolicyCode, BigDecimal bandCharge,
                          BigDecimal nonRefundableTotal, BigDecimal totalChargeBeforeCap, BigDecimal totalCharge,
                          boolean capApplied, BigDecimal suggestedRefund) {
    }

}
