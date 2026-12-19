package com.boxhilltravel.customer.domain.vo;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/** One day of a proposal version shown to the customer (#142 Step 2.4). Destination ids are
 * resolved to display names here; the admin editor works with ids directly. */
@Data
public class CustomerProposalDayVo {

    private Integer dayNumber;

    private LocalDate dayDate;

    private String title;

    private String description;

    private String fromDestination;

    private String toDestination;

    private String meals;

    private String hotelName;

    private List<CustomerProposalActivityVo> activities;

}
