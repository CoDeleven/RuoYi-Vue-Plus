package com.boxhilltravel.core.util;

import com.boxhilltravel.core.domain.HolidaysOrderTraveler;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #79: the pure rules behind the traveller-details lock. */
@Tag("dev")
class TravelerDetailsCheckerTest {

    private HolidaysOrderTraveler travelerWithPassport(String number, LocalDate expiry) {
        HolidaysOrderTraveler traveler = new HolidaysOrderTraveler();
        traveler.setPassportNumber(number);
        traveler.setPassportExpiryDate(expiry);
        return traveler;
    }

    @Test
    void isCompleteRequiresBothPassportNumberAndExpiry() {
        assertTrue(TravelerDetailsChecker.isComplete(travelerWithPassport("PA123", LocalDate.now().plusYears(1))));
        assertFalse(TravelerDetailsChecker.isComplete(travelerWithPassport(null, LocalDate.now().plusYears(1))));
        assertFalse(TravelerDetailsChecker.isComplete(travelerWithPassport("", LocalDate.now().plusYears(1))));
        assertFalse(TravelerDetailsChecker.isComplete(travelerWithPassport("PA123", null)));
    }

    @Test
    void allCompleteIsFalseForAnEmptyList() {
        assertFalse(TravelerDetailsChecker.allComplete(List.of()));
    }

    @Test
    void allCompleteRequiresEveryTraveler() {
        HolidaysOrderTraveler complete = travelerWithPassport("PA123", LocalDate.now().plusYears(1));
        HolidaysOrderTraveler incomplete = travelerWithPassport(null, null);
        assertTrue(TravelerDetailsChecker.allComplete(List.of(complete)));
        assertFalse(TravelerDetailsChecker.allComplete(List.of(complete, incomplete)));
    }

    @Test
    void isLatinNameAcceptsLatinLettersSpacesHyphensAndApostrophes() {
        assertTrue(TravelerDetailsChecker.isLatinName("Jean-Pierre O'Neil"));
        assertTrue(TravelerDetailsChecker.isLatinName(null));
        assertTrue(TravelerDetailsChecker.isLatinName(""));
    }

    @Test
    void isLatinNameRejectsNonLatinScripts() {
        assertFalse(TravelerDetailsChecker.isLatinName("张三"));
    }

    @Test
    void passportValidSixMonthsAfterReturnRequiresTheFullSixMonths() {
        LocalDate returnDate = LocalDate.of(2027, 1, 1);
        assertTrue(TravelerDetailsChecker.passportValidSixMonthsAfterReturn(returnDate.plusMonths(6), returnDate));
        assertTrue(TravelerDetailsChecker.passportValidSixMonthsAfterReturn(returnDate.plusMonths(7), returnDate));
        assertFalse(TravelerDetailsChecker.passportValidSixMonthsAfterReturn(returnDate.plusMonths(6).minusDays(1), returnDate));
        assertFalse(TravelerDetailsChecker.passportValidSixMonthsAfterReturn(null, returnDate));
    }
}
