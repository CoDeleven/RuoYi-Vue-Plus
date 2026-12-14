package com.boxhilltravel.core.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * Staff reply to a customer contact-us message, holidays_contact_us_reply.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("holidays_contact_us_reply")
public class HolidaysContactUsReply extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long contactUsId;

    private String replyBody;

    private String sentTo;

    private LocalDateTime sentAt;

    /**
     * SUCCESS or FAILED.
     */
    private String sendStatus;

    private String errorMessage;

}
