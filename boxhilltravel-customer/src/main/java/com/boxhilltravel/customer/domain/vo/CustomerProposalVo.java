package com.boxhilltravel.customer.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * {@code GET /api/v1/tailor-made/proposals/{proposalNo}} and the "My trips" list row (#142 Step
 * 2.4).
 */
@Data
public class CustomerProposalVo {

    private String proposalNo;

    private String title;

    private String status;

    private CustomerProposalVersionVo version;

    private List<CustomerProposalVersionSummaryVo> versions;

    private Long orderId;

    private String orderNo;

}
