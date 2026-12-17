package com.boxhilltravel.core.constant;

import org.dromara.common.core.exception.ServiceException;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/**
 * {@code holidays_customer_contact_us.pipeline_status} (#142): one place for the tailor-made
 * enquiry pipeline, so every caller (public submit, admin API, webhook) agrees on which moves
 * are allowed. {@code WON} and {@code ACCEPTED} are set only by the system - never accepted as
 * a direct staff status change.
 */
public enum EnquiryPipelineStatus {

    NEW,
    CONTACTED,
    PROPOSAL_SENT,
    /** Set only by the system when a proposal is accepted (Step 2) or an order is converted. */
    ACCEPTED,
    /** Set only by the system once the order is paid. */
    WON,
    ON_HOLD,
    LOST;

    /** Statuses a staff member may never set directly through {@code PUT /{id}/status}. */
    private static final Set<EnquiryPipelineStatus> SYSTEM_ONLY = EnumSet.of(ACCEPTED, WON);

    public static EnquiryPipelineStatus fromValue(String value) {
        if (value == null) {
            return null;
        }
        return Arrays.stream(values())
            .filter(status -> status.name().equals(value))
            .findFirst()
            .orElseThrow(() -> new ServiceException("Unknown enquiry status: " + value));
    }

    /**
     * Validates a staff-requested move from the current status to {@code target}. Throws with a
     * clear message rather than silently allowing an invalid pipeline jump.
     */
    public static void validateStaffMove(EnquiryPipelineStatus current, EnquiryPipelineStatus target) {
        if (target == null) {
            throw new ServiceException("Enquiry status is required");
        }
        if (SYSTEM_ONLY.contains(target)) {
            throw new ServiceException("Status " + target + " can only be set by the system, not chosen directly");
        }
        if (current == target) {
            return;
        }
        if (current == WON) {
            throw new ServiceException("A won enquiry's status cannot be changed");
        }
        if (target == LOST) {
            // LOST is reachable from any open state.
            return;
        }
        if (current == LOST) {
            // A lost enquiry can only be reopened to CONTACTED.
            if (target != CONTACTED) {
                throw new ServiceException("A lost enquiry can only be reopened to Contacted");
            }
            return;
        }
        // Otherwise: NEW/CONTACTED/PROPOSAL_SENT/ON_HOLD can move forward/sideways between
        // themselves, but never "backward" past ACCEPTED/WON (those are system-only anyway, so
        // the only remaining targets here are NEW, CONTACTED, PROPOSAL_SENT, ON_HOLD).
    }

}
