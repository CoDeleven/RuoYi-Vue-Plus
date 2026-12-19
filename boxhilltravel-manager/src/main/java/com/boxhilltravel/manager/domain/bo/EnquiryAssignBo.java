package com.boxhilltravel.manager.domain.bo;

import lombok.Data;

import java.util.List;

/**
 * {@code PUT /boxhilltravel_manager/enquiry/{id}/assign} and the bulk form of the same endpoint
 * (#142). {@code ids} is only used by the bulk endpoint; the single-id endpoint ignores it.
 */
@Data
public class EnquiryAssignBo {

    private List<Long> ids;

    /** Null unassigns the enquiry/enquiries. */
    private Long assigneeId;

}
