package com.boxhilltravel.core.util;

import com.boxhilltravel.core.domain.cancellation.CancellationPolicy;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cancellation charges (#158): every boundary day and worked example the owner approved,
 * plus the US-Eastern-Time requirement and the paid-amount cap.
 */
@Tag("dev")
@Tag("prod")
class CancellationChargeCalculatorTest {

    private static final String CURRENT_CODE = CancellationPolicy.STD_2026_12_10.code();

    @Test
    void newTableBoundaryDays() {
        assertEquals(5, CancellationPolicy.STD_2026_12_10.percentFor(90));
        assertEquals(10, CancellationPolicy.STD_2026_12_10.percentFor(89));
        assertEquals(10, CancellationPolicy.STD_2026_12_10.percentFor(60));
        assertEquals(20, CancellationPolicy.STD_2026_12_10.percentFor(59));
        assertEquals(20, CancellationPolicy.STD_2026_12_10.percentFor(30));
        assertEquals(50, CancellationPolicy.STD_2026_12_10.percentFor(29));
        assertEquals(50, CancellationPolicy.STD_2026_12_10.percentFor(15));
        assertEquals(100, CancellationPolicy.STD_2026_12_10.percentFor(14));
        assertEquals(100, CancellationPolicy.STD_2026_12_10.percentFor(0));
        // No-show / request after departure: still the 0-day band, never a negative one.
        assertEquals(100, CancellationPolicy.STD_2026_12_10.percentFor(-3));
    }

    @Test
    void oldTableBoundaryDays() {
        CancellationPolicy old = CancellationPolicy.STD_2025_12_05;
        assertEquals(10, old.percentFor(90));
        assertEquals(15, old.percentFor(89));
        assertEquals(15, old.percentFor(60));
        assertEquals(25, old.percentFor(59));
        assertEquals(25, old.percentFor(45));
        assertEquals(40, old.percentFor(44));
        assertEquals(40, old.percentFor(30));
        assertEquals(60, old.percentFor(29));
        assertEquals(60, old.percentFor(15));
        assertEquals(100, old.percentFor(14));
    }

    @Test
    void daysBeforeDepartureUsesEasternTimeNotServerOrUtcDate() {
        LocalDate departure = LocalDate.of(2026, 3, 1);
        // 2026-01-01T04:30Z is still 2025-12-31 23:30 in America/New_York (UTC-5 in winter).
        ZonedDateTime justBeforeMidnightEt = ZonedDateTime.of(2026, 1, 1, 4, 30, 0, 0, ZoneOffset.UTC);
        // One hour later it is 2026-01-01 00:30 in America/New_York: the ET calendar day rolled over.
        ZonedDateTime justAfterMidnightEt = ZonedDateTime.of(2026, 1, 1, 5, 30, 0, 0, ZoneOffset.UTC);

        long daysBefore = CancellationChargeCalculator.daysBeforeDeparture(departure, justBeforeMidnightEt);
        long daysAfter = CancellationChargeCalculator.daysBeforeDeparture(departure, justAfterMidnightEt);

        assertEquals(daysBefore - 1, daysAfter, "crossing ET midnight must change the day count even though the UTC date did not roll over the same way");
    }

    @Test
    void requestOnDepartureDayIsZeroDays() {
        LocalDate departure = LocalDate.of(2026, 6, 15);
        ZonedDateTime request = ZonedDateTime.of(2026, 6, 15, 10, 0, 0, 0, CancellationChargeCalculator.REQUEST_TIME_ZONE);
        assertEquals(0, CancellationChargeCalculator.daysBeforeDeparture(departure, request));
    }

    @Test
    void workedExample_120Days500DepositPaid() {
        // One traveller, USD 2,000 trip, 120 days, USD 500 deposit paid -> charge 100, refund 400.
        CancellationChargeCalculator.Result result = CancellationChargeCalculator.calculate(
            new BigDecimal("2000"), new BigDecimal("500"), List.of(), 120, CURRENT_CODE);
        assertEquals(new BigDecimal("100.00"), result.totalCharge());
        assertEquals(new BigDecimal("400.00"), result.suggestedRefund());
        assertFalse(result.capApplied());
    }

    @Test
    void workedExample_70DaysDepositPaid() {
        // 70 days, deposit paid -> charge 200, refund 300.
        CancellationChargeCalculator.Result result = CancellationChargeCalculator.calculate(
            new BigDecimal("2000"), new BigDecimal("500"), List.of(), 70, CURRENT_CODE);
        assertEquals(new BigDecimal("200.00"), result.totalCharge());
        assertEquals(new BigDecimal("300.00"), result.suggestedRefund());
    }

    @Test
    void workedExample_40Days2000Paid() {
        // 40 days, 2,000 paid -> charge 400, refund 1,600.
        CancellationChargeCalculator.Result result = CancellationChargeCalculator.calculate(
            new BigDecimal("2000"), new BigDecimal("2000"), List.of(), 40, CURRENT_CODE);
        assertEquals(new BigDecimal("400.00"), result.totalCharge());
        assertEquals(new BigDecimal("1600.00"), result.suggestedRefund());
    }

    @Test
    void workedExample_20Days() {
        // 20 days -> charge 1,000, refund 1,000.
        CancellationChargeCalculator.Result result = CancellationChargeCalculator.calculate(
            new BigDecimal("2000"), new BigDecimal("2000"), List.of(), 20, CURRENT_CODE);
        assertEquals(new BigDecimal("1000.00"), result.totalCharge());
        assertEquals(new BigDecimal("1000.00"), result.suggestedRefund());
    }

    @Test
    void workedExample_40DaysWithNonRefundableFlight() {
        // With a separate non-refundable USD 500 flight at 40 days -> charges 900, refund 1,600.
        CancellationChargeCalculator.Result result = CancellationChargeCalculator.calculate(
            new BigDecimal("2000"), new BigDecimal("2500"),
            List.of(new CancellationChargeCalculator.NonRefundableItem("Flight", new BigDecimal("500"))),
            40, CURRENT_CODE);
        assertEquals(new BigDecimal("400.00"), result.bandCharge());
        assertEquals(new BigDecimal("500.00"), result.nonRefundableTotal());
        assertEquals(new BigDecimal("900.00"), result.totalCharge());
        assertEquals(new BigDecimal("1600.00"), result.suggestedRefund());
        assertFalse(result.capApplied());
    }

    @Test
    void workedExample_capAppliedToDepositOnly() {
        // USD 8,000 trip, 75 days, only USD 500 deposit paid -> 10% = 800, capped at 500, refund 0.
        CancellationChargeCalculator.Result result = CancellationChargeCalculator.calculate(
            new BigDecimal("8000"), new BigDecimal("500"), List.of(), 75, CURRENT_CODE);
        assertEquals(new BigDecimal("800.00"), result.bandCharge());
        assertTrue(result.capApplied());
        assertEquals(new BigDecimal("500.00"), result.totalCharge());
        assertEquals(BigDecimal.ZERO.setScale(2), result.suggestedRefund());
    }

    @Test
    void preCutoverOrderUsesWhicheverTableIsLower() {
        // At 50 days: new table (30-59 band) is 20%, old table (45-59 band) is 25%. An order
        // placed under the old policy must still get the lower, current-table charge.
        CancellationChargeCalculator.Result result = CancellationChargeCalculator.calculate(
            new BigDecimal("2000"), new BigDecimal("2000"), List.of(), 50, CancellationPolicy.STD_2025_12_05.code());
        assertEquals(20, result.bandPercent());
        assertEquals(CancellationPolicy.STD_2026_12_10.code(), result.appliedPolicyCode());
        assertEquals(new BigDecimal("400.00"), result.totalCharge());
    }

    @Test
    void unknownOrNullPolicyCodeIsTreatedAsTheOldestTable() {
        // An order placed before policy versioning existed: still gets the lower of the two.
        CancellationChargeCalculator.Result result = CancellationChargeCalculator.calculate(
            new BigDecimal("2000"), new BigDecimal("2000"), List.of(), 50, null);
        assertEquals(20, result.bandPercent());
    }

    @Test
    void partialPartyCancellationScalesWithTheCancellingTravellersOwnBase() {
        // Two of four travellers cancel: the calculator is called with just their own
        // chargeBase/amountPaid share, not the whole order's.
        CancellationChargeCalculator.Result oneTraveller = CancellationChargeCalculator.calculate(
            new BigDecimal("2000"), new BigDecimal("2000"), List.of(), 40, CURRENT_CODE);
        CancellationChargeCalculator.Result twoTravellers = CancellationChargeCalculator.calculate(
            new BigDecimal("4000"), new BigDecimal("4000"), List.of(), 40, CURRENT_CODE);
        assertEquals(oneTraveller.totalCharge().multiply(BigDecimal.valueOf(2)), twoTravellers.totalCharge());
    }
}
