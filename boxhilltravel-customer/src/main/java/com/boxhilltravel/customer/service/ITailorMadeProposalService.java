package com.boxhilltravel.customer.service;

import com.boxhilltravel.customer.domain.bo.AcceptProposalBo;
import com.boxhilltravel.customer.domain.bo.RequestProposalChangesBo;
import com.boxhilltravel.customer.domain.vo.AcceptProposalResultVo;
import com.boxhilltravel.customer.domain.vo.CustomerProposalVo;

import java.util.List;

/**
 * Customer-facing tailor-made proposal API (#142 Step 2.4). The logged-in customer only ever
 * sees their own proposals - everything here must check ownership and return 404, not 403, for
 * anyone else's.
 */
public interface ITailorMadeProposalService {

    List<CustomerProposalVo> listMine();

    CustomerProposalVo getByProposalNo(String proposalNo);

    CustomerProposalVo getVersionByNo(String proposalNo, Integer versionNo);

    /** The public "view without login" link (#240): looked up by proposal number + access token
     * instead of the logged-in customer's ownership. */
    CustomerProposalVo getByAccessToken(String proposalNo, String accessToken, Integer versionNo);

    AcceptProposalResultVo accept(String proposalNo, AcceptProposalBo bo, String clientIp);

    void requestChanges(String proposalNo, RequestProposalChangesBo bo);

}
