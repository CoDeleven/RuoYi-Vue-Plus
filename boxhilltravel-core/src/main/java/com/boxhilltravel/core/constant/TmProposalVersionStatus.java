package com.boxhilltravel.core.constant;

/**
 * {@code holidays_tm_proposal_version.status} (#142 Step 2). A version is editable only while
 * {@code DRAFT}; once {@code SENT} it is immutable and a revision creates a new version instead.
 */
public final class TmProposalVersionStatus {

    public static final String DRAFT = "DRAFT";
    public static final String SENT = "SENT";
    public static final String SUPERSEDED = "SUPERSEDED";
    public static final String CHANGES_REQUESTED = "CHANGES_REQUESTED";
    public static final String ACCEPTED = "ACCEPTED";
    public static final String EXPIRED = "EXPIRED";

    private TmProposalVersionStatus() {
    }
}
