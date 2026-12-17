package com.boxhilltravel.customer.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** One row of {@code versions[]} on {@link CustomerProposalVo} (#142 Step 2.4). */
@Data
public class CustomerProposalVersionSummaryVo {

    private Integer versionNo;

    private String status;

    private LocalDateTime sentTime;

}
