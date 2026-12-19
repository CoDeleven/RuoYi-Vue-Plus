package com.boxhilltravel.core.constant;

/**
 * {@code holidays_tm_proposal.status} (#142 Step 2): the whole proposal's state, one level above
 * {@link TmProposalVersionStatus} which tracks an individual version.
 */
public final class TmProposalStatus {

    public static final String DRAFT = "DRAFT";
    public static final String SENT = "SENT";
    public static final String CHANGES_REQUESTED = "CHANGES_REQUESTED";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String EXPIRED = "EXPIRED";
    public static final String WITHDRAWN = "WITHDRAWN";

    private TmProposalStatus() {
    }
}
