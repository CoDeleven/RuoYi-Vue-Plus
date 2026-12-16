package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.HolidaysContactUsReply;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.common.translation.annotation.Translation;
import org.dromara.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Staff reply to a customer contact-us message, view object.
 */
@Data
@AutoMapper(target = HolidaysContactUsReply.class)
public class HolidaysContactUsReplyVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long contactUsId;

    private String replyBody;

    private String sentTo;

    private LocalDateTime sentAt;

    private String sendStatus;

    private String errorMessage;

    private Long createBy;

    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "createBy")
    private String createByName;

    private LocalDateTime createTime;

}
