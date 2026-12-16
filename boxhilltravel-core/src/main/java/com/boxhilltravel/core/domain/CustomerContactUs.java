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
