package com.boxhilltravel.core.constant;

/**
 * {@code holidays_order.traveler_status} (#79): whether an order's traveller details are
 * complete and whether the customer has locked them in.
 */
public final class TravelerDetailsStatus {

    /** At least one traveller is missing passport number or expiry (#55 made these optional
     * at checkout). */
    public static final String INCOMPLETE = "INCOMPLETE";

    /** Every traveller's details are filled in; the customer has not confirmed them yet. */
    public static final String PENDING_CONFIRMATION = "PENDING_CONFIRMATION";

    /** The customer confirmed the details, or the deadline passed and they were auto-locked.
     * Only staff can change traveller details from here. */
    public static final String CONFIRMED = "CONFIRMED";

    private TravelerDetailsStatus() {
    }
}
