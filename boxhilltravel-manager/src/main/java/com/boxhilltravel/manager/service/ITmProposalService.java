package com.boxhilltravel.manager.service;

import com.boxhilltravel.manager.domain.bo.CopyFromTourBo;
import com.boxhilltravel.manager.domain.bo.CreateProposalBo;
import com.boxhilltravel.manager.domain.bo.ExtendProposalBo;
import com.boxhilltravel.manager.domain.bo.SendProposalBo;
import com.boxhilltravel.manager.domain.bo.StaffConvertProposalBo;
import com.boxhilltravel.manager.domain.bo.TmProposalDaysBo;
import com.boxhilltravel.manager.domain.bo.TmProposalVersionHeaderBo;
import com.boxhilltravel.manager.domain.bo.WithdrawProposalBo;
import com.boxhilltravel.manager.domain.vo.ConvertToOrderResultVo;
import com.boxhilltravel.manager.domain.vo.TmProposalVersionDetailVo;
import com.boxhilltravel.manager.domain.vo.TmProposalWithVersionsVo;

import java.util.List;

/**
 * Admin tailor-made proposal editor API (#142 Step 2).
 */
public interface ITmProposalService {

    Long create(CreateProposalBo bo);

    List<TmProposalWithVersionsVo> listByEnquiry(Long enquiryId);

    TmProposalVersionDetailVo getVersionDetail(Long versionId);

    void updateVersionHeader(Long versionId, TmProposalVersionHeaderBo bo);

    void replaceDays(Long versionId, TmProposalDaysBo bo);

    void copyFromTour(Long versionId, CopyFromTourBo bo);

    Long createNewVersion(Long proposalId);

    void send(Long versionId, SendProposalBo bo);

    void extend(Long versionId, ExtendProposalBo bo);

    void withdraw(Long proposalId, WithdrawProposalBo bo);

    ConvertToOrderResultVo convertToOrder(Long versionId, StaffConvertProposalBo bo);

    /** @return how many reminder emails were sent */
    int sendExpiryReminders(int daysBeforeExpiry);

    /** @return how many proposal versions were marked EXPIRED */
    int expireOverdueProposals();

}
