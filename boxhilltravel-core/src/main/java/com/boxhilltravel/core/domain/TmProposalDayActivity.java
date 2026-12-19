package com.boxhilltravel.core.domain;

import lombok.Data;

import java.io.Serializable;

/**
 * One row of {@code holidays_tm_proposal_day.activities} (#142 Step 2).
 */
@Data
public class TmProposalDayActivity implements Serializable {

    private String title;

    private String subtitle;

    private String description;

    private String icon;

}
