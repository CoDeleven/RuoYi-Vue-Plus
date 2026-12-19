package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.util.Map;

/**
 * Enquiry counts per pipeline status, for the pipeline board tabs (#142 1.4).
 */
@Data
public class EnquirySummaryVo {

    /** Status name -> open-enquiry count, e.g. {"NEW": 4, "CONTACTED": 2, ...}. */
    private Map<String, Long> countsByStatus;

    private long total;

}
