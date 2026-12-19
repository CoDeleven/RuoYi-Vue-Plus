package com.boxhilltravel.core.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Customer contact us record.
 */
@Data
@TableName("holidays_customer_contact_us")
public class CustomerContactUs {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String fullName;

    private String emailAddress;

    private String phoneNumber;

    private String enquiryType;

    private String message;

    private String ipAddress;

    /**
     * 0 unread, 1 read.
     */
    private Integer readStatus;

    private LocalDateTime readTime;

    private LocalDateTime lastRepliedAt;

    private Long repliedBy;

    private String messagingApp;

    private String messagingAppName;

    private String messagingId;

    private String preferredContactMethod;

    private String bestContactTime;

    /** 0 new, 1 in progress, 2 resolved (#152 B11). */
    private Integer handleStatus;

    private Long assigneeId;

    /** Internal note for staff only; never shown or emailed to the customer (#152 B11). */
    private String staffNote;

    /** Soft delete: 0 active, 1 deleted (#152 B11). This table has no established soft-delete
     * convention elsewhere in the project, so it is a plain flag checked explicitly in queries
     * rather than a global {@code @TableLogic}. */
    private Integer deleted;

    /** GENERAL | TAILOR_MADE, see {@code EnquiryCategory} (#142). */
    private String enquiryCategory;

    /** The tailor-made pipeline stage, see {@code EnquiryPipelineStatus} (#142). Unused for a
     * GENERAL enquiry, which stays on {@code readStatus}/{@code handleStatus} as before. */
    private String pipelineStatus;

    /** sys_user.user_id of the linked website account, if any (#142). */
    private Long customerUserId;

    private String destination;

    /** The tour the customer wants to customise, if any (#142). */
    private Long tourId;

    private String travelWhen;

    private LocalDate startDate;

    private Integer adults;

    private Integer children;

    private String budgetPerPerson;

    /** EMAIL | WHATSAPP (#142). */
    private String replyChannel;

    /** Required when {@code pipelineStatus} moves to LOST (#142). */
    private String lostReason;

    /** Required when {@code lostReason} is OTHER (#142). */
    private String lostNote;

    /** The order created from this enquiry, if converted (#142). */
    private Long orderId;

    private LocalDateTime lastContactTime;

    private LocalDate nextFollowUp;

    /** home | tailor-made | contact | tour page (#142). */
    private String sourcePage;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
