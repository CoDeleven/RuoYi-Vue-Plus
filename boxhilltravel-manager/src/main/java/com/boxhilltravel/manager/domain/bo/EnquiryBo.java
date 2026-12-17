package com.boxhilltravel.manager.domain.bo;

import lombok.Data;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin enquiry list/summary query filters (#142).
 */
@Data
public class EnquiryBo {

    /** GENERAL | TAILOR_MADE; null means no filter. */
    private String enquiryCategory;

    /** Multiple pipeline statuses may be requested at once (the pipeline board shows several
     * columns); null/empty means no status filter. */
    private List<String> pipelineStatus;

    /** A staff user id, or the literal {@code "me"} for the current user. */
    private String assigneeId;

    private Long customerUserId;

    /** Matches against name, email, phone or message. */
    private String keyword;

    private LocalDate createTimeFrom;

    private LocalDate createTimeTo;

    private LocalDate nextFollowUpBefore;

    /** When true, only enquiries whose {@code nextFollowUp} has already passed. */
    private Boolean overdueFollowUp;

    private Map<String, Object> params = new HashMap<>();

}
