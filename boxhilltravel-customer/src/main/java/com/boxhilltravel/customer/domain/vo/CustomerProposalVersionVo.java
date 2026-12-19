package com.boxhilltravel.customer.domain.vo;

import com.boxhilltravel.core.domain.TmProposalNonRefundableItem;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * A proposal version as the customer sees it (#142 Step 2.4). Deliberately excludes
 * {@code internalNote} and anything cost/margin related - this type is never used admin-side.
 */
@Data
public class CustomerProposalVersionVo {

    private Integer versionNo;

    private LocalDateTime sentTime;

    private LocalDateTime validUntil;

    private boolean expired;

    private LocalDate startDate;

    private LocalDate endDate;

    private Integer nights;

    private Integer adults;

    private Integer children;

    private String hotelLevel;

    private String hotelNotes;

    private String roomArrangement;

    private String introText;

    private String customerMessage;

    private List<CustomerProposalDayVo> days;

    private List<String> inclusions;

    private List<String> exclusions;

    private String currency;

    private BigDecimal totalPrice;

    private BigDecimal pricePerPerson;

    private List<TmProposalNonRefundableItem> nonRefundableItems;

    private CustomerProposalPaymentVo payment;

    private String cancellationPolicyCode;

    private String termsVersion;

}
