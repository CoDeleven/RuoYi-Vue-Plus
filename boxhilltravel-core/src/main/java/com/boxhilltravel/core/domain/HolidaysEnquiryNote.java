package com.boxhilltravel.core.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * An enquiry's activity log: every pipeline status change, assignment, proposal event and
 * conversion, plus manual notes/calls/emails/WhatsApp messages staff log (#142).
 */
@Data
@TableName("holidays_enquiry_note")
public class HolidaysEnquiryNote implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long enquiryId;

    /** NOTE | CALL | EMAIL | WHATSAPP | STATUS | SYSTEM. */
    private String noteType;

    private String content;

    private String statusFrom;

    private String statusTo;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

}
