package com.boxhilltravel.customer.service.impl;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The tour_counts endpoint (#194) used to hit the database once per destination node, per
 * country, to collect a country's descendant destination ids. It now walks a single
 * already-loaded parent/children map in memory; these tests cover that walk directly.
 */
@Tag("dev")
@Tag("prod")
class HolidaysDestinationCustomerServiceImplTest {

    @Test
    void collectsTheRootAndEveryDescendantAcrossMultipleLevels() {
        // country(1) -> city(10), city(11); city(10) -> suburb(100)
        Map<Long, List<Long>> childrenByParentId = Map.of(
            1L, List.of(10L, 11L),
            10L, List.of(100L)
        );

        Set<Long> ids = HolidaysDestinationCustomerServiceImpl.collectDescendantIds(1L, childrenByParentId);

        assertEquals(Set.of(1L, 10L, 11L, 100L), ids);
    }

    @Test
    void aLeafWithNoChildrenReturnsOnlyItself() {
        Set<Long> ids = HolidaysDestinationCustomerServiceImpl.collectDescendantIds(42L, Map.of());
        assertEquals(Set.of(42L), ids);
    }

    @Test
    void doesNotLoopForeverIfTheMapAccidentallyContainsACycle() {
        // Not a real shape (destinations form a tree), but the walk must still terminate.
        Map<Long, List<Long>> childrenByParentId = Map.of(
            1L, List.of(2L),
            2L, List.of(1L)
        );

        Set<Long> ids = HolidaysDestinationCustomerServiceImpl.collectDescendantIds(1L, childrenByParentId);

        assertEquals(Set.of(1L, 2L), ids);
        assertTrue(ids.size() < 100, "must terminate instead of looping forever");
    }
}
