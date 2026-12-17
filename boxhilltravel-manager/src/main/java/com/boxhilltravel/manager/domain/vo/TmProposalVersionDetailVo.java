package com.boxhilltravel.manager.domain.vo;

import com.boxhilltravel.core.domain.TmProposalNonRefundableItem;
import com.boxhilltravel.core.domain.vo.HolidaysTmProposalDayVo;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * {@code GET /boxhilltravel_manager/tm-proposal/versions/{id}} and {@code .../preview} (#142
 * Step 2). Admin-facing: includes {@code internalNote}, unlike the customer-facing VO.
 */
@Data
public class TmProposalVersionDetailVo {

    private Long id;
    private Long proposalId;
    private String proposalNo;
    private Long enquiryId;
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
    private boolean expired;
    private String customerMessage;
    private String internalNote;
    private String changeRequest;
    private LocalDateTime changeRequestTime;
    private LocalDateTime acceptedTime;
    private Long acceptedByUserId;
    private String termsVersion;
    private Integer viewCount;
    private LocalDateTime firstViewedTime;
    private List<HolidaysTmProposalDayVo> days;

}
