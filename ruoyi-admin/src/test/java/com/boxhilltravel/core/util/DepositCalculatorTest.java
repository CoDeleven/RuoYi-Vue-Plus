package com.boxhilltravel.core.util;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #136: the deposit/balance split and its eligibility rules. */
@Tag("dev")
@Tag("prod")
class DepositCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);

    @Test
    void offersADepositWellBeforeDeparture() {
        DepositCalculator.Result result = DepositCalculator.calculate(2, new BigDecimal("2000.00"),
            new BigDecimal("500"), TODAY.plusDays(120), TODAY, 60);

        assertTrue(result.eligible());
        assertEquals(new BigDecimal("1000.00"), result.depositAmount());
        assertEquals(new BigDecimal("1000.00"), result.balanceAmount());
        assertEquals(TODAY.plusDays(60), result.balanceDueDate());
    }

    @Test
    void refusesADepositWhenBookingWithinTheBalanceDueWindow() {
        DepositCalculator.Result result = DepositCalculator.calculate(2, new BigDecimal("2000.00"),
            new BigDecimal("500"), TODAY.plusDays(60), TODAY, 60);

        assertFalse(result.eligible(), "the balance would already be due the moment it was charged");
        assertNull(result.depositAmount());
        assertNull(result.balanceAmount());
        assertNull(result.balanceDueDate());
    }

    @Test
    void offersADepositRightAtTheEdgeOfTheWindow() {
        DepositCalculator.Result result = DepositCalculator.calculate(1, new BigDecimal("1000.00"),
            new BigDecimal("500"), TODAY.plusDays(61), TODAY, 60);

        assertTrue(result.eligible());
    }

    @Test
    void takesFullPaymentWhenTheDepositWouldCoverTheWholeOrder() {
        DepositCalculator.Result result = DepositCalculator.calculate(1, new BigDecimal("400.00"),
            new BigDecimal("500"), TODAY.plusDays(120), TODAY, 60);

        assertFalse(result.eligible(), "a deposit >= the order total has no balance left to defer");
    }

    @Test
    void refusesADepositWithNoDepartureDate() {
        DepositCalculator.Result result = DepositCalculator.calculate(2, new BigDecimal("2000.00"),
            new BigDecimal("500"), null, TODAY, 60);

        assertFalse(result.eligible());
    }

    @Test
    void scalesWithTravellerCount() {
        DepositCalculator.Result result = DepositCalculator.calculate(4, new BigDecimal("8000.00"),
            new BigDecimal("500"), TODAY.plusDays(120), TODAY, 60);

        assertEquals(new BigDecimal("2000.00"), result.depositAmount());
        assertEquals(new BigDecimal("6000.00"), result.balanceAmount());
    }

    // #230: the configured default deposit is USD 500; it must not be silently applied to a
    // non-USD order with no tour-specific override.

    @Test
    void canOfferTheConfiguredDefaultDepositOnAUsdOrder() {
        assertTrue(DepositCalculator.canOfferDeposit(false, "USD"));
        assertTrue(DepositCalculator.canOfferDeposit(false, "usd"), "currency match is case-insensitive");
    }

    @Test
    void refusesTheConfiguredDefaultDepositOnANonUsdOrderWithNoOverride() {
        assertFalse(DepositCalculator.canOfferDeposit(false, "AUD"));
        assertFalse(DepositCalculator.canOfferDeposit(false, null));
    }

    @Test
    void aTourSpecificOverrideIsAlwaysTrustedRegardlessOfCurrency() {
        assertTrue(DepositCalculator.canOfferDeposit(true, "AUD"));
        assertTrue(DepositCalculator.canOfferDeposit(true, null));
    }
}
