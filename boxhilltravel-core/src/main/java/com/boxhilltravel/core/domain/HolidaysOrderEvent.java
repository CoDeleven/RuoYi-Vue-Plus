package com.boxhilltravel.core.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * An order's history: every status change, plus any other write worth showing staff
 * (traveller edits, notes) is written here as it happens (#134).
 */
@Data
@TableName("holidays_order_event")
public class HolidaysOrderEvent implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long orderId;

    /** Null when the event isn't a status change (e.g. a traveller edit or a note). */
    private Integer statusFrom;

    private Integer statusTo;

    /** What happened, e.g. "CONFIRMED", "CANCELLED", "TRAVELER_EDITED", "NOTE". */
    private String eventType;

    private String note;

    /** Null for a system/scheduler/webhook-triggered event. */
    private Long actorUserId;

    private LocalDateTime createTime;

}
