package com.boxhilltravel.core.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * One version of a tailor-made proposal (#142 Step 2): editable only while {@code DRAFT}; once
 * {@code SENT} it is immutable and a revision creates {@code version_no + 1} instead. No
 * {@code create_dept} column - unlike most entities here, a version is never created directly by
 * an admin-list "create" action, only through the proposal it belongs to.
 */
@Data
@TableName("holidays_tm_proposal_version")
public class HolidaysTmProposalVersion implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long proposalId;

    private Integer versionNo;

    /** See {@code TmProposalVersionStatus}. */
    private String status;

    private Long basedOnTourId;

    private LocalDate startDate;

    private LocalDate endDate;

    private Integer nights;

    private Integer adults;

    private Integer children;

    /** STANDARD_3 | SUPERIOR_4 | DELUXE_5 | MIXED (dict holidays_hotel_level). */
    private String hotelLevel;

    private String hotelNotes;

    private String roomArrangement;

    private String introText;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> inclusions;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> exclusions;

    private String currency;

    private BigDecimal totalPrice;

    private BigDecimal pricePerPerson;

    private BigDecimal nonRefundableAmount;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<TmProposalNonRefundableItem> nonRefundableItems;

    private BigDecimal depositPerPerson;

    private String cancellationPolicyCode;

    private Integer validDays;

    private LocalDateTime sentTime;

    private LocalDateTime validUntil;

    private String customerMessage;

    /** Never returned by the public customer API. */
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

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
