package com.boxhilltravel.payment.constant;

/**
 * Webhook inbox processing statuses.
 */
public final class WebhookStatus {

    public static final String PENDING = "PENDING";
    public static final String PROCESSING = "PROCESSING";
    public static final String SUCCEEDED = "SUCCEEDED";
    public static final String FAILED = "FAILED";
    /** Gave up after repeated failures; no longer retried automatically (#152 B8). */
    public static final String DEAD = "DEAD";

    private WebhookStatus() {
    }
}
