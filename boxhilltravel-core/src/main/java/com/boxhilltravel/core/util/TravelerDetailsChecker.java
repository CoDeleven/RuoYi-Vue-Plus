package com.boxhilltravel.core.util;

import com.boxhilltravel.core.domain.HolidaysOrderTraveler;
import org.dromara.common.core.utils.StringUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Pure checks shared by the customer confirm endpoint, the staff admin endpoints and the
 * scheduler (#79): no database or side effects, so every rule can be covered by a plain test.
 */
public final class TravelerDetailsChecker {

    /** Letters (with diacritics), spaces, hyphens and apostrophes - matches a name on a
     * machine-readable passport. */
    private static final Pattern LATIN_NAME = Pattern.compile("^[\\p{IsLatin}\\s'-]+$");

    private TravelerDetailsChecker() {
    }

    public static boolean isComplete(HolidaysOrderTraveler traveler) {
        return StringUtils.isNotBlank(traveler.getPassportNumber()) && traveler.getPassportExpiryDate() != null;
    }

    public static boolean allComplete(List<HolidaysOrderTraveler> travelers) {
        return travelers != null && !travelers.isEmpty() && travelers.stream().allMatch(TravelerDetailsChecker::isComplete);
    }

    public static boolean isLatinName(String name) {
        return StringUtils.isBlank(name) || LATIN_NAME.matcher(name).matches();
    }

    /** The passport must still be valid at least 6 months after the trip ends (#79's stricter
     * rule for the final confirmation, separate from #55's booking-time "not already expired"
     * check). */
    public static boolean passportValidSixMonthsAfterReturn(LocalDate passportExpiryDate, LocalDate returnDate) {
        if (passportExpiryDate == null || returnDate == null) {
            return false;
        }
        return !passportExpiryDate.isBefore(returnDate.plusMonths(6));
    }

}
