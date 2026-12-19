package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One row of {@code GET /boxhilltravel_manager/tm-proposal/by-enquiry/{enquiryId}}'s version list (#142 Step 2). */
@Data
public class TmProposalVersionSummaryVo {

    private Long id;
    private Integer versionNo;
    private String status;
    private LocalDateTime sentTime;
    private LocalDateTime validUntil;
    private BigDecimal totalPrice;
    private String currency;

}
