package com.boxhilltravel.customer.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.constant.TmProposalStatus;
import com.boxhilltravel.core.constant.TmProposalVersionStatus;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysDestination;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysTmProposal;
import com.boxhilltravel.core.domain.HolidaysTmProposalDay;
import com.boxhilltravel.core.domain.HolidaysTmProposalVersion;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysDestinationMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalDayMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalVersionMapper;
import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.core.util.TailorMadeDepositCalculator;
import com.boxhilltravel.customer.domain.bo.AcceptProposalBo;
import com.boxhilltravel.customer.domain.bo.RequestProposalChangesBo;
import com.boxhilltravel.customer.domain.vo.AcceptProposalResultVo;
import com.boxhilltravel.customer.domain.vo.CustomerProposalActivityVo;
import com.boxhilltravel.customer.domain.vo.CustomerProposalDayVo;
import com.boxhilltravel.customer.domain.vo.CustomerProposalPaymentVo;
import com.boxhilltravel.customer.domain.vo.CustomerProposalVersionSummaryVo;
import com.boxhilltravel.customer.domain.vo.CustomerProposalVersionVo;
import com.boxhilltravel.customer.domain.vo.CustomerProposalVo;
import com.boxhilltravel.customer.service.ITailorMadeProposalService;
import com.boxhilltravel.payment.service.TailorMadeProposalAcceptService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.constant.HttpStatus;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.dromara.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Customer-facing tailor-made proposal API implementation (#142 Step 2.4).
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class TailorMadeProposalServiceImpl implements ITailorMadeProposalService {

    private static final int NOT_DELETED = 0;

    private final HolidaysTmProposalMapper proposalMapper;
    private final HolidaysTmProposalVersionMapper versionMapper;
    private final HolidaysTmProposalDayMapper dayMapper;
    private final CustomerContactUsMapper contactUsMapper;
    private final HolidaysOrderMapper orderMapper;
    private final HolidaysDestinationMapper destinationMapper;
    private final EnquiryEventRecorder eventRecorder;
    private final TailorMadeProposalAcceptService acceptService;
    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;

    @Override
    public List<CustomerProposalVo> listMine() {
        Long userId = LoginHelper.getUserId();
        List<Long> enquiryIds = contactUsMapper.selectList(Wrappers.lambdaQuery(CustomerContactUs.class)
                .eq(CustomerContactUs::getCustomerUserId, userId)
                .eq(CustomerContactUs::getDeleted, NOT_DELETED))
            .stream().map(CustomerContactUs::getId).toList();

        var wrapper = Wrappers.lambdaQuery(HolidaysTmProposal.class).eq(HolidaysTmProposal::getCustomerUserId, userId);
        if (!enquiryIds.isEmpty()) {
            wrapper.or().in(HolidaysTmProposal::getEnquiryId, enquiryIds);
        }
        List<HolidaysTmProposal> proposals = proposalMapper.selectList(wrapper).stream()
            // A proposal still being drafted was never sent and must never be visible to the customer.
            .filter(proposal -> proposal.getCurrentVersionId() != null || proposal.getAcceptedVersionId() != null)
            .sorted((a, b) -> b.getId().compareTo(a.getId()))
            .toList();
        return proposals.stream().map(this::toVo).toList();
    }

    @Override
    public CustomerProposalVo getByProposalNo(String proposalNo) {
        HolidaysTmProposal proposal = requireOwnedProposal(proposalNo);
        Long versionId = proposal.getAcceptedVersionId() != null ? proposal.getAcceptedVersionId() : proposal.getCurrentVersionId();
        if (versionId == null) {
            throw new ServiceException("Proposal not found", HttpStatus.NOT_FOUND);
        }
        HolidaysTmProposalVersion version = versionMapper.selectById(versionId);
        markViewed(version);
        return toVo(proposal, version);
    }

    @Override
    public CustomerProposalVo getByAccessToken(String proposalNo, String accessToken, Integer versionNo) {
        HolidaysTmProposal proposal = proposalMapper.selectOne(Wrappers.lambdaQuery(HolidaysTmProposal.class)
            .eq(HolidaysTmProposal::getProposalNo, proposalNo));
        // Same "not found" message whether the proposal number doesn't exist or the token is
        // wrong/expired - never confirm to a caller that a given proposal number is real.
        if (proposal == null || !proposal.getAccessToken().equals(accessToken)) {
            throw new ServiceException("Proposal not found", HttpStatus.NOT_FOUND);
        }
        HolidaysTmProposalVersion version;
        if (versionNo != null) {
            version = versionMapper.selectOne(Wrappers.lambdaQuery(HolidaysTmProposalVersion.class)
                .eq(HolidaysTmProposalVersion::getProposalId, proposal.getId())
                .eq(HolidaysTmProposalVersion::getVersionNo, versionNo));
            if (version == null || TmProposalVersionStatus.DRAFT.equals(version.getStatus())) {
                throw new ServiceException("Proposal version not found", HttpStatus.NOT_FOUND);
            }
        } else {
            Long versionId = proposal.getAcceptedVersionId() != null ? proposal.getAcceptedVersionId() : proposal.getCurrentVersionId();
            if (versionId == null) {
                throw new ServiceException("Proposal not found", HttpStatus.NOT_FOUND);
            }
            version = versionMapper.selectById(versionId);
        }
        markViewed(version);
        return toVo(proposal, version);
    }

    @Override
    public CustomerProposalVo getVersionByNo(String proposalNo, Integer versionNo) {
        HolidaysTmProposal proposal = requireOwnedProposal(proposalNo);
        HolidaysTmProposalVersion version = versionMapper.selectOne(Wrappers.lambdaQuery(HolidaysTmProposalVersion.class)
            .eq(HolidaysTmProposalVersion::getProposalId, proposal.getId())
            .eq(HolidaysTmProposalVersion::getVersionNo, versionNo));
        if (version == null || TmProposalVersionStatus.DRAFT.equals(version.getStatus())) {
            // A version that was never sent is not something the customer should ever see,
            // including an older one - same 404 treatment as "not yours".
            throw new ServiceException("Proposal version not found", HttpStatus.NOT_FOUND);
        }
        return toVo(proposal, version);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AcceptProposalResultVo accept(String proposalNo, AcceptProposalBo bo, String clientIp) {
        HolidaysTmProposal proposal = requireOwnedProposal(proposalNo);
        TailorMadeProposalAcceptService.AcceptResult result = acceptService.accept(
            proposal.getId(), bo.getVersionNo(), bo.getPaymentPlan(), LoginHelper.getUserId(), clientIp, null);
        AcceptProposalResultVo vo = new AcceptProposalResultVo();
        vo.setOrderId(result.orderId());
        vo.setOrderNo(result.orderNo());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void requestChanges(String proposalNo, RequestProposalChangesBo bo) {
        HolidaysTmProposal proposal = requireOwnedProposal(proposalNo);
        HolidaysTmProposalVersion version = versionMapper.selectOne(Wrappers.lambdaQuery(HolidaysTmProposalVersion.class)
            .eq(HolidaysTmProposalVersion::getProposalId, proposal.getId())
            .eq(HolidaysTmProposalVersion::getVersionNo, bo.getVersionNo()));
        if (version == null || !TmProposalVersionStatus.SENT.equals(version.getStatus())) {
            throw new ServiceException("This proposal version is not open for change requests");
        }
        LocalDateTime now = LocalDateTime.now();
        version.setStatus(TmProposalVersionStatus.CHANGES_REQUESTED);
        version.setChangeRequest(StringUtils.trim(bo.getMessage()));
        version.setChangeRequestTime(now);
        versionMapper.updateById(version);

        proposal.setStatus(TmProposalStatus.CHANGES_REQUESTED);
        proposalMapper.updateById(proposal);

        eventRecorder.record(proposal.getEnquiryId(), "SYSTEM",
            "Customer requested changes to proposal " + proposal.getProposalNo() + " v" + version.getVersionNo() + ": " + bo.getMessage(),
            null, null, LoginHelper.getUserId());

        sendChangeRequestEmail(proposal, version, bo.getMessage());
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private HolidaysTmProposal requireOwnedProposal(String proposalNo) {
        HolidaysTmProposal proposal = proposalMapper.selectOne(Wrappers.lambdaQuery(HolidaysTmProposal.class)
            .eq(HolidaysTmProposal::getProposalNo, proposalNo));
        if (proposal == null) {
            throw new ServiceException("Proposal not found", HttpStatus.NOT_FOUND);
        }
        Long userId = LoginHelper.getUserId();
        boolean owned = userId.equals(proposal.getCustomerUserId());
        if (!owned) {
            CustomerContactUs enquiry = contactUsMapper.selectOne(Wrappers.lambdaQuery(CustomerContactUs.class)
                .eq(CustomerContactUs::getId, proposal.getEnquiryId())
                .eq(CustomerContactUs::getDeleted, NOT_DELETED));
            owned = enquiry != null && userId.equals(enquiry.getCustomerUserId());
        }
        if (!owned) {
            // Same "not found" for someone else's proposal as for a proposal that doesn't exist -
            // never confirm to a caller that a given proposal number belongs to someone else.
            throw new ServiceException("Proposal not found", HttpStatus.NOT_FOUND);
        }
        return proposal;
    }

    private void markViewed(HolidaysTmProposalVersion version) {
        if (version == null) {
            return;
        }
        version.setViewCount((version.getViewCount() == null ? 0 : version.getViewCount()) + 1);
        if (version.getFirstViewedTime() == null) {
            version.setFirstViewedTime(LocalDateTime.now());
        }
        versionMapper.updateById(version);
    }

    private CustomerProposalVo toVo(HolidaysTmProposal proposal) {
        Long versionId = proposal.getAcceptedVersionId() != null ? proposal.getAcceptedVersionId() : proposal.getCurrentVersionId();
        HolidaysTmProposalVersion version = versionId == null ? null : versionMapper.selectById(versionId);
        return toVo(proposal, version);
    }

    private CustomerProposalVo toVo(HolidaysTmProposal proposal, HolidaysTmProposalVersion version) {
        CustomerProposalVo vo = new CustomerProposalVo();
        vo.setProposalNo(proposal.getProposalNo());
        vo.setTitle(proposal.getTitle());
        vo.setStatus(proposal.getStatus());
        vo.setOrderId(proposal.getOrderId());
        if (proposal.getOrderId() != null) {
            HolidaysOrder order = orderMapper.selectById(proposal.getOrderId());
            vo.setOrderNo(order == null ? null : order.getOrderNo());
        }
        vo.setVersion(version == null ? null : toVersionVo(version));
        List<HolidaysTmProposalVersion> versions = versionMapper.selectList(Wrappers.lambdaQuery(HolidaysTmProposalVersion.class)
                .eq(HolidaysTmProposalVersion::getProposalId, proposal.getId())
                .ne(HolidaysTmProposalVersion::getStatus, TmProposalVersionStatus.DRAFT))
            .stream().sorted((a, b) -> b.getVersionNo().compareTo(a.getVersionNo())).toList();
        vo.setVersions(versions.stream().map(v -> {
            CustomerProposalVersionSummaryVo summary = new CustomerProposalVersionSummaryVo();
            summary.setVersionNo(v.getVersionNo());
            summary.setStatus(v.getStatus());
            summary.setSentTime(v.getSentTime());
            return summary;
        }).toList());
        return vo;
    }

    private CustomerProposalVersionVo toVersionVo(HolidaysTmProposalVersion version) {
        CustomerProposalVersionVo vo = new CustomerProposalVersionVo();
        vo.setVersionNo(version.getVersionNo());
        vo.setSentTime(version.getSentTime());
        vo.setValidUntil(version.getValidUntil());
        vo.setExpired(version.getValidUntil() != null && version.getValidUntil().isBefore(LocalDateTime.now()));
        vo.setStartDate(version.getStartDate());
        vo.setEndDate(version.getEndDate());
        vo.setNights(version.getNights());
        vo.setAdults(version.getAdults());
        vo.setChildren(version.getChildren());
        vo.setHotelLevel(version.getHotelLevel());
        vo.setHotelNotes(version.getHotelNotes());
        vo.setRoomArrangement(version.getRoomArrangement());
        vo.setIntroText(version.getIntroText());
        vo.setCustomerMessage(version.getCustomerMessage());
        vo.setInclusions(version.getInclusions());
        vo.setExclusions(version.getExclusions());
        vo.setCurrency(version.getCurrency());
        vo.setTotalPrice(version.getTotalPrice());
        vo.setPricePerPerson(version.getPricePerPerson());
        vo.setNonRefundableItems(version.getNonRefundableItems());
        vo.setCancellationPolicyCode(version.getCancellationPolicyCode());
        vo.setTermsVersion(version.getTermsVersion());
        vo.setDays(toDayVos(version.getId()));

        TailorMadeDepositCalculator.Result deposit = acceptService.calculatePayment(version);
        CustomerProposalPaymentVo payment = new CustomerProposalPaymentVo();
        payment.setDepositAllowed(deposit.depositAllowed());
        payment.setDepositNow(deposit.depositAllowed() ? deposit.depositNow() : null);
        payment.setFullNow(version.getTotalPrice());
        payment.setBalance(deposit.depositAllowed() ? deposit.balance() : null);
        payment.setBalanceDueDate(deposit.depositAllowed() ? deposit.balanceDueDate() : null);
        vo.setPayment(payment);
        return vo;
    }

    private List<CustomerProposalDayVo> toDayVos(Long versionId) {
        List<HolidaysTmProposalDay> days = dayMapper.selectList(Wrappers.lambdaQuery(HolidaysTmProposalDay.class)
            .eq(HolidaysTmProposalDay::getVersionId, versionId)
            .orderByAsc(HolidaysTmProposalDay::getDayNumber));
        if (days.isEmpty()) {
            return List.of();
        }
        List<Long> destinationIds = days.stream()
            .flatMap(d -> java.util.stream.Stream.of(d.getFromDestinationId(), d.getToDestinationId()))
            .filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, String> destinationNames = destinationIds.isEmpty() ? Map.of() : destinationMapper.selectList(
                Wrappers.lambdaQuery(HolidaysDestination.class).in(HolidaysDestination::getId, destinationIds))
            .stream().collect(Collectors.toMap(HolidaysDestination::getId, HolidaysDestination::getName, (a, b) -> a));

        return days.stream().map(day -> {
            CustomerProposalDayVo vo = new CustomerProposalDayVo();
            vo.setDayNumber(day.getDayNumber());
            vo.setDayDate(day.getDayDate());
            vo.setTitle(day.getTitle());
            vo.setDescription(day.getDescription());
            vo.setFromDestination(destinationNames.get(day.getFromDestinationId()));
            vo.setToDestination(destinationNames.get(day.getToDestinationId()));
            vo.setMeals(day.getMeals());
            vo.setHotelName(day.getHotelName());
            vo.setActivities(day.getActivities() == null ? List.of() : day.getActivities().stream().map(a -> {
                CustomerProposalActivityVo activity = new CustomerProposalActivityVo();
                activity.setTitle(a.getTitle());
                activity.setSubtitle(a.getSubtitle());
                activity.setDescription(a.getDescription());
                return activity;
            }).toList());
            return vo;
        }).toList();
    }

    private void sendChangeRequestEmail(HolidaysTmProposal proposal, HolidaysTmProposalVersion version, String message) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || !notifyProperties.isEnabled() || notifyProperties.getEmail().isEmpty()) {
            return;
        }
        try {
            String adminLink = StringUtils.appendIfMissing(notifyProperties.getAdminUrl(), "/") + "boxhilltravel_manager/enquiry/" + proposal.getEnquiryId();
            String html = "<p>The customer requested changes to proposal <strong>" + HtmlUtils.htmlEscape(proposal.getProposalNo())
                + "</strong> v" + version.getVersionNo() + ":</p>"
                + "<p>" + HtmlUtils.htmlEscape(message) + "</p>"
                + "<p><a href=\"" + adminLink + "\">View enquiry</a></p>";
            for (String to : notifyProperties.getEmail()) {
                MailBuilder.of().to(to).subject("Change request: " + proposal.getProposalNo()).html(html).send();
            }
        } catch (Exception ex) {
            log.warn("Failed to send the change-request team email, proposalId={}", proposal.getId(), ex);
        }
    }

}
