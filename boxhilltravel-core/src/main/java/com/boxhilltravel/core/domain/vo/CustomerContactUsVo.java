package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.CustomerContactUs;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.translation.annotation.Translation;
import org.dromara.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Customer contact us view object.
 */
@Data
@AutoMapper(target = CustomerContactUs.class)
public class CustomerContactUsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String fullName;

    private String emailAddress;

    private String phoneNumber;

    private String enquiryType;

    private String message;

    private String ipAddress;

    private Integer readStatus;

    private LocalDateTime readTime;

    private LocalDateTime lastRepliedAt;

    private Long repliedBy;

    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "repliedBy")
    private String repliedByName;

    private String messagingApp;

    private String messagingAppName;

    private String messagingId;

    private String preferredContactMethod;

    private String bestContactTime;

    /** 0 new, 1 in progress, 2 resolved (#152 B11). */
    private Integer handleStatus;

    private Long assigneeId;

    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "assigneeId")
    private String assigneeName;

    /** Internal note for staff only; never shown or emailed to the customer (#152 B11). */
    private String staffNote;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public String getReadStatusText() {
        return Integer.valueOf(1).equals(readStatus) ? "Read" : "Unread";
    }

    public String getHandleStatusText() {
        if (Integer.valueOf(1).equals(handleStatus)) {
            return "In progress";
        }
        if (Integer.valueOf(2).equals(handleStatus)) {
            return "Resolved";
        }
        return "New";
    }

    public boolean isRead() {
        return Integer.valueOf(1).equals(readStatus);
    }

    public boolean isReplied() {
        return lastRepliedAt != null;
    }

    public boolean hasMessage() {
        return StringUtils.isNotBlank(message);
    }

}
