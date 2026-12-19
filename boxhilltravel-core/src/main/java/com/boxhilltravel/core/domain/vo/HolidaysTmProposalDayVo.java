package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.HolidaysTmProposalDay;
import com.boxhilltravel.core.domain.TmProposalDayActivity;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/**
 * Proposal day view object (#142 Step 2).
 */
@Data
@AutoMapper(target = HolidaysTmProposalDay.class)
public class HolidaysTmProposalDayVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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
    private String hotelLevel;
    private List<TmProposalDayActivity> activities;
    private String imageUrl;
    private Integer sortOrder;

}
