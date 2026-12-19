package com.boxhilltravel.core.util;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #142: tailor-made deposit math - the standard per-traveller deposit plus any non-refundable
 * supplier items, paid together and capped at the trip total. */
@Tag("dev")
@Tag("prod")
class TailorMadeDepositCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);

    @Test
    void addsNonRefundableItemsOnTopOfTheStandardDeposit() {
        TailorMadeDepositCalculator.Result result = TailorMadeDepositCalculator.calculate(2, new BigDecimal("10000.00"),
            new BigDecimal("1200.00"), new BigDecimal("500"), TODAY.plusDays(120), TODAY, 60);

        assertTrue(result.depositAllowed());
        // 2 x 500 deposit + 1200 non-refundable = 2200
        assertEquals(new BigDecimal("2200.00"), result.depositNow());
        assertEquals(new BigDecimal("7800.00"), result.balance());
        assertEquals(TODAY.plusDays(60), result.balanceDueDate());
    }

    @Test
    void chargesInFullWhenDepositPlusNonRefundableWouldCoverTheWholeTrip() {
        TailorMadeDepositCalculator.Result result = TailorMadeDepositCalculator.calculate(1, new BigDecimal("900.00"),
            new BigDecimal("500.00"), new BigDecimal("500"), TODAY.plusDays(120), TODAY, 60);

        // 500 deposit + 500 non-refundable = 1000, capped at the 900 total -> nothing left to defer,
        // so the "amount now" collapses to the full trip total and there is no balance.
        assertFalse(result.depositAllowed());
        assertEquals(new BigDecimal("900.00"), result.depositNow());
        assertNull(result.balance());
    }

    @Test
    void refusesADepositWithinTheBalanceDueWindow() {
        TailorMadeDepositCalculator.Result result = TailorMadeDepositCalculator.calculate(2, new BigDecimal("10000.00"),
            BigDecimal.ZERO, new BigDecimal("500"), TODAY.plusDays(30), TODAY, 60);

        assertFalse(result.depositAllowed(), "the trip starts inside the balance-due window");
    }

    @Test
    void treatsANullNonRefundableAmountAsZero() {
        TailorMadeDepositCalculator.Result result = TailorMadeDepositCalculator.calculate(2, new BigDecimal("10000.00"),
            null, new BigDecimal("500"), TODAY.plusDays(120), TODAY, 60);

        assertTrue(result.depositAllowed());
        assertEquals(new BigDecimal("1000.00"), result.depositNow());
    }

}
