package com.boxhilltravel.core.constant;

/**
 * {@code holidays_customer_contact_us.enquiry_category} (#142).
 */
public final class EnquiryCategory {

    public static final String GENERAL = "GENERAL";

    public static final String TAILOR_MADE = "TAILOR_MADE";

    /** {@code enquiryType} values that mean a tailor-made enquiry when the caller does not send
     * {@code enquiryCategory} directly; kept in one place so the public submit endpoint and the
     * backfill migration agree. */
    public static final java.util.Set<String> TAILOR_MADE_ENQUIRY_TYPES = java.util.Set.of(
        "Tailor-made quote", "Package Customisation", "Group Travel");

    private EnquiryCategory() {
    }
}
