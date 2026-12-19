package com.boxhilltravel.core.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/**
 * One day of a {@link HolidaysTmProposalVersion}'s itinerary (#142 Step 2). The whole list is
 * replaced as a unit by the editor ({@code PUT .../versions/{id}/days}), so there is no separate
 * audit trail per day.
 */
@Data
@TableName("holidays_tm_proposal_day")
public class HolidaysTmProposalDay implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long versionId;

    private Integer dayNumber;

    private LocalDate dayDate;

    private String title;

    private String description;

    private Long fromDestinationId;

    private Long toDestinationId;

    private String meals;

    private String hotelName;

    /** Override for this night only; falls back to the version's hotelLevel when null. */
    private String hotelLevel;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<TmProposalDayActivity> activities;

    private String imageUrl;

    private Integer sortOrder;

}
