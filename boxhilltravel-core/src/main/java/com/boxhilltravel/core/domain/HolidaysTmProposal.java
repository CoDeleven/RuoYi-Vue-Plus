package com.boxhilltravel.core.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * A tailor-made proposal for one enquiry (#142 Step 2): the header row above its
 * {@link HolidaysTmProposalVersion} history. One enquiry may have more than one proposal (a
 * second trip idea), though the common case is one.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("holidays_tm_proposal")
public class HolidaysTmProposal extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String proposalNo;

    /** Random token for the public "view without login" link (#240). */
    private String accessToken;

    private Long enquiryId;

    private Long customerUserId;

    private String title;

    /** See {@code TmProposalStatus}. */
    private String status;

    /** The latest SENT version, if any. */
    private Long currentVersionId;

    private Long acceptedVersionId;

    private Long orderId;

}
