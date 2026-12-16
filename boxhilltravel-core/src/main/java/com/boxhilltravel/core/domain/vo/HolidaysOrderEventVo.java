package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.HolidaysOrderEvent;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.common.translation.annotation.Translation;
import org.dromara.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * One row of an order's history, for the admin order detail page (#134).
 */
@Data
@AutoMapper(target = HolidaysOrderEvent.class)
public class HolidaysOrderEventVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long orderId;

    private Integer statusFrom;

    private Integer statusTo;

    private String eventType;

    private String note;

    private Long actorUserId;

    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "actorUserId")
    private String actorName;

    private LocalDateTime createTime;

}
