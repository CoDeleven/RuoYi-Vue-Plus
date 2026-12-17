package com.boxhilltravel.core.constant;

/**
 * {@code holidays_order_payment.payment_type} (#136). An order on the {@link PaymentPlan#DEPOSIT}
 * plan has two payment rows over time (deposit, then balance); every other order has exactly one.
 */
public final class PaymentType {

    /** The only payment on a {@link PaymentPlan#FULL} order. */
    public static final String FULL = "FULL";

    /** The first payment on a {@link PaymentPlan#DEPOSIT} order. */
    public static final String DEPOSIT = "DEPOSIT";

    /** The second, later payment on a {@link PaymentPlan#DEPOSIT} order. */
    public static final String BALANCE = "BALANCE";

    /** An extra payment for a price increase from a free booking change (#137), e.g. a moved
     * departure, an added traveller, or an added single room. An order can have any number of
     * these over its lifetime, on top of its FULL/DEPOSIT/BALANCE payment(s). */
    public static final String AMENDMENT = "AMENDMENT";

    private PaymentType() {
    }
}
