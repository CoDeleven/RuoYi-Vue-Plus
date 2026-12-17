package com.boxhilltravel.customer.domain.vo;

import lombok.Data;

/** {@code POST /api/v1/tailor-made/proposals/{proposalNo}/accept} response (#142 Step 2.4). */
@Data
public class AcceptProposalResultVo {

    private Long orderId;

    private String orderNo;

}
