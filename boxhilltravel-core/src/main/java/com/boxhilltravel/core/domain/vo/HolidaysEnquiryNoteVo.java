package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.HolidaysEnquiryNote;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.common.translation.annotation.Translation;
import org.dromara.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Enquiry note/activity view object (#142).
 */
@Data
@AutoMapper(target = HolidaysEnquiryNote.class)
public class HolidaysEnquiryNoteVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long enquiryId;

    private String noteType;

    private String content;

    private String statusFrom;

    private String statusTo;

    private Long createBy;

    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "createBy")
    private String createByName;

    private LocalDateTime createTime;

}
