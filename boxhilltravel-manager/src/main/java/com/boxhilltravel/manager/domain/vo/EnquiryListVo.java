package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Admin enquiry list row (#142 1.4).
 */
@Data
public class EnquiryListVo {

    private Long id;

    private LocalDateTime createTime;

    private String enquiryCategory;

    private String pipelineStatus;

    private String fullName;

    private String emailAddress;

    private String phoneNumber;

    private String replyChannel;

    private String destination;

    private Long tourId;

    private String tourName;

    private String travelWhen;

    private Integer adults;

    private Integer children;

    private Long assigneeId;

    private String assigneeName;

    private LocalDateTime lastContactTime;

    private LocalDate nextFollowUp;

    /** Step 2 fields; always null until the proposal editor exists. */
    private Integer latestProposalVersion;

    private String latestProposalStatus;

    private LocalDateTime proposalExpiresAt;

    private Long orderId;

    private String orderNo;

    private String lostReason;

    private Integer readStatus;

}
