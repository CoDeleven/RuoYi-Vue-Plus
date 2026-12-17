package com.boxhilltravel.core.domain.cancellation;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** #33: a tour's own cancellation-policy override. */
@Tag("dev")
class CancellationPolicyTest {

    @Test
    void forTourDefaultsToCurrentWhenNoOverrideIsSet() {
        assertSame(CancellationPolicy.current(), CancellationPolicy.forTour(null));
        assertSame(CancellationPolicy.current(), CancellationPolicy.forTour(""));
        assertSame(CancellationPolicy.current(), CancellationPolicy.forTour("  "));
    }

    @Test
    void forTourDefaultsToCurrentForAnUnrecognisedCode() {
        // Unlike fromCode(), an unknown code here must not fall back to the oldest table.
        assertSame(CancellationPolicy.current(), CancellationPolicy.forTour("SOME-FUTURE-POLICY-NOT-CODED-YET"));
    }

    @Test
    void forTourHonoursAKnownOverride() {
        assertSame(CancellationPolicy.STD_2025_12_05, CancellationPolicy.forTour("STD-2025-12-05"));
        assertEquals("STD-2025-12-05", CancellationPolicy.forTour("STD-2025-12-05").code());
    }
}
