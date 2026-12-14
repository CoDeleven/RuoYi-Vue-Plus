package com.boxhilltravel.payment.event;

/**
 * Published after an order's "paid" webhook transaction commits, so the team notification
 * email only ever reflects state that actually made it into the database.
 *
 * @param orderId order id
 */
public record OrderPaidEvent(Long orderId) {
}
