package com.boxhilltravel.core.constant;

/**
 * {@code holidays_order.order_type} (#142).
 */
public final class OrderType {

    /** A normal booking against a tour departure, with seats reserved. */
    public static final String STANDARD = "STANDARD";

    /** A tailor-made trip order: no departure, no seats, priced and agreed by staff (#142). */
    public static final String TAILOR_MADE = "TAILOR_MADE";

    private OrderType() {
    }
}
