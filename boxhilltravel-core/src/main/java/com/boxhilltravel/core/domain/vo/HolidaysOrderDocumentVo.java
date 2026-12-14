package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.HolidaysOrderDocument;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.common.translation.annotation.Translation;
import org.dromara.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Order document (voucher/travel document) view object.
 */
@Data
@AutoMapper(target = HolidaysOrderDocument.class)
public class HolidaysOrderDocumentVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long orderId;

    private Long ossId;

    @Translation(type = TransConstant.OSS_ID_TO_URL, mapper = "ossId")
    private String ossUrl;

    private String label;

    private String documentType;

    private Long createBy;

    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "createBy")
    private String createByName;

    private LocalDateTime createTime;

}
