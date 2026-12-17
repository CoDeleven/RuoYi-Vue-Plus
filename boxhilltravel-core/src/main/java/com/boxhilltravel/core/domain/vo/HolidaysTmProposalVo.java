package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.HolidaysTmProposal;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Proposal header view object (#142 Step 2).
 */
@Data
@AutoMapper(target = HolidaysTmProposal.class)
public class HolidaysTmProposalVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String proposalNo;

    private Long enquiryId;

    private Long customerUserId;

    private String title;

    private String status;

    private Long currentVersionId;

    private Long acceptedVersionId;

    private Long orderId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

}
