package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** {@code GET /boxhilltravel_manager/tm-proposal/by-enquiry/{enquiryId}} (#142 Step 2). */
@Data
public class TmProposalWithVersionsVo {

    private Long id;
    private String proposalNo;
    private Long enquiryId;
    private Long customerUserId;
    private String title;
    private String status;
    private Long currentVersionId;
    private Long acceptedVersionId;
    private Long orderId;
    private String orderNo;
    private LocalDateTime createTime;
    private List<TmProposalVersionSummaryVo> versions;

}
