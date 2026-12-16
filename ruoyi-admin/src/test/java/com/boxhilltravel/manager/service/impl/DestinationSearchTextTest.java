package com.boxhilltravel.manager.service.impl;

import com.boxhilltravel.core.constant.DestinationPlaceType;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Destination search ignores accents: what the admin types is folded to plain A-Z before it is
 * compared with the plain-English name_en.
 */
@Tag("dev")
@Tag("prod")
class DestinationSearchTextTest {

    @Test
    void foldsAccentsAndSpecialLetters() {
        assertEquals("Ha Noi", HolidaysDestinationServiceImpl.toPlainAscii("Hà Nội"));
        assertEquals("Da Nang", HolidaysDestinationServiceImpl.toPlainAscii("Đà Nẵng"));
        assertEquals("Lodz", HolidaysDestinationServiceImpl.toPlainAscii("Łódź"));
        assertEquals("Diyarbakir", HolidaysDestinationServiceImpl.toPlainAscii("Diyarbakır"));
        assertEquals("Istanbul", HolidaysDestinationServiceImpl.toPlainAscii("İstanbul"));
        assertEquals("Hue", HolidaysDestinationServiceImpl.toPlainAscii(" Huế "));
        assertEquals("", HolidaysDestinationServiceImpl.toPlainAscii(null));
    }

    @Test
    void placeTypeIsCaseInsensitiveAndKnown() {
        assertEquals("Autonomous region", DestinationPlaceType.canonical("  autonomous   REGION "));
        assertEquals("City", DestinationPlaceType.canonical("city"));
        assertNull(DestinationPlaceType.canonical("Town"));
    }
}
