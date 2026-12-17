package com.boxhilltravel.core.domain.cancellation;

import java.util.List;

/**
 * A cancellation-charge band table, effective from a given date. Bands are evaluated from the
 * highest {@code minDaysInclusive} down; the first band whose {@code minDaysInclusive} is at or
 * below the actual days-before-departure applies, so a band table must always end in a 0-day band.
 */
public enum CancellationPolicy {

    /** Effective 10 Dec 2026 onward. */
    STD_2026_12_10("STD-2026-12-10", List.of(
        new Band(90, 5),
        new Band(60, 10),
        new Band(30, 20),
        new Band(15, 50),
        new Band(0, 100)
    )),

    /** Effective 5-9 Dec 2026, superseded by {@link #STD_2026_12_10}. Kept only so orders placed
     * in that window can still be charged under whichever table is lower, per policy. */
    STD_2025_12_05("STD-2025-12-05", List.of(
        new Band(90, 10),
        new Band(60, 15),
        new Band(45, 25),
        new Band(30, 40),
        new Band(15, 60),
        new Band(0, 100)
    ));

    /** The policy code stored on an order at checkout, e.g. in emails and refund breakdowns. */
    private final String code;
    private final List<Band> bands;

    CancellationPolicy(String code, List<Band> bands) {
        this.code = code;
        this.bands = bands;
    }

    public String code() {
        return code;
    }

    /** The current standard policy applied to every new order at checkout. */
    public static CancellationPolicy current() {
        return STD_2026_12_10;
    }

    /** Resolves a stored order policy code, falling back to the oldest known table for an
     * unrecognised or missing code (an order placed before policy versioning existed). */
    public static CancellationPolicy fromCode(String code) {
        for (CancellationPolicy policy : values()) {
            if (policy.code.equals(code)) {
                return policy;
            }
        }
        return STD_2025_12_05;
    }

    /** Resolves a tour's own cancellation-policy override (#33), defaulting to the current
     * standard policy - not the oldest table - when the tour has none set or an unrecognised
     * code. Unlike {@link #fromCode}, which assumes a missing code means an old order, a tour
     * with no override should show and charge the current policy, not a legacy one. */
    public static CancellationPolicy forTour(String tourPolicyCode) {
        if (tourPolicyCode == null || tourPolicyCode.isBlank()) {
            return current();
        }
        for (CancellationPolicy policy : values()) {
            if (policy.code.equals(tourPolicyCode)) {
                return policy;
            }
        }
        return current();
    }

    /** Charge percentage (0-100) for the given whole days before departure. Negative days
     * (the request arrived on or after the departure date) are treated as the 0-day band. */
    public int percentFor(long daysBeforeDeparture) {
        long days = Math.max(daysBeforeDeparture, 0);
        for (Band band : bands) {
            if (days >= band.minDaysInclusive()) {
                return band.percent();
            }
        }
        // Bands always include a 0-day entry; unreachable in practice.
        return 100;
    }

    public record Band(int minDaysInclusive, int percent) {
    }

}
