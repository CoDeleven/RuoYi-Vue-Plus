package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.HolidaysTmProposalVersion;
import com.boxhilltravel.core.domain.TmProposalNonRefundableItem;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Proposal version view object (#142 Step 2). Internal only - {@code internalNote} is deliberately
 * still present here (admin use); the public customer-facing VO is a separate, narrower class
 * that never includes it.
 */
@Data
@AutoMapper(target = HolidaysTmProposalVersion.class)
public class HolidaysTmProposalVersionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long proposalId;
    private Integer versionNo;
    private String status;
    private Long basedOnTourId;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer nights;
    private Integer adults;
    private Integer children;
    private String hotelLevel;
    private String hotelNotes;
    private String roomArrangement;
    private String introText;
    private List<String> inclusions;
    private List<String> exclusions;
    private String currency;
    private BigDecimal totalPrice;
    private BigDecimal pricePerPerson;
    private BigDecimal nonRefundableAmount;
    private List<TmProposalNonRefundableItem> nonRefundableItems;
    private BigDecimal depositPerPerson;
    private String cancellationPolicyCode;
    private Integer validDays;
    private LocalDateTime sentTime;
    private LocalDateTime validUntil;
    private String customerMessage;
    private String internalNote;
    private String changeRequest;
    private LocalDateTime changeRequestTime;
    private LocalDateTime acceptedTime;
    private Long acceptedByUserId;
    private String acceptedIp;
    private String termsVersion;
    private Integer viewCount;
    private LocalDateTime firstViewedTime;
    private LocalDateTime reminderSentTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

}
