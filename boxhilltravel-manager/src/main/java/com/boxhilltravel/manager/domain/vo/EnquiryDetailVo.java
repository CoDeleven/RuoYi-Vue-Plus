package com.boxhilltravel.manager.domain.vo;

import com.boxhilltravel.core.domain.vo.HolidaysEnquiryNoteVo;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Admin enquiry detail (#142 1.4): the enquiry plus its activity log, linked customer, linked
 * order and tailor-made proposals (Step 2), if any.
 */
@Data
public class EnquiryDetailVo {

    private Long id;

    private LocalDateTime createTime;

    private String enquiryCategory;

    private String pipelineStatus;

    private String fullName;

    private String emailAddress;

    private String phoneNumber;

    private String message;

    private String enquiryType;

    private String replyChannel;

    private String destination;

    private Long tourId;

    private String tourName;

    private String travelWhen;

    private LocalDate startDate;

    private Integer adults;

    private Integer children;

    private String budgetPerPerson;

    private String sourcePage;

    private Long assigneeId;

    private String assigneeName;

    private Long customerUserId;

    private String customerName;

    private String customerEmail;

    private LocalDateTime lastContactTime;

    private LocalDate nextFollowUp;

    private String lostReason;

    private String lostNote;

    private Long orderId;

    private String orderNo;

    private Integer orderStatus;

    private List<HolidaysEnquiryNoteVo> notes;

    private List<TmProposalWithVersionsVo> proposals;

}
