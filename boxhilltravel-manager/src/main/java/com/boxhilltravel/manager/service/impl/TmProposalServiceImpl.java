package com.boxhilltravel.manager.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.config.DepositProperties;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.config.TailorMadeProperties;
import com.boxhilltravel.core.constant.EnquiryPipelineStatus;
import com.boxhilltravel.core.constant.TmProposalStatus;
import com.boxhilltravel.core.constant.TmProposalVersionStatus;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.cancellation.CancellationPolicy;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysTmProposal;
import com.boxhilltravel.core.domain.HolidaysTmProposalDay;
import com.boxhilltravel.core.domain.HolidaysTmProposalVersion;
import com.boxhilltravel.core.domain.HolidaysTour;
import com.boxhilltravel.core.domain.HolidaysTourItinerary;
import com.boxhilltravel.core.domain.HolidaysTourItineraryActivity;
import com.boxhilltravel.core.domain.HolidaysTourServiceItem;
import com.boxhilltravel.core.domain.TmProposalDayActivity;
import com.boxhilltravel.core.domain.TmProposalNonRefundableItem;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalDayMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalVersionMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryActivityMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.mapper.HolidaysTourServiceItemMapper;
import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.core.util.ProposalNoGenerator;
import com.boxhilltravel.manager.domain.bo.CopyFromTourBo;
import com.boxhilltravel.manager.domain.bo.CreateProposalBo;
import com.boxhilltravel.manager.domain.bo.ExtendProposalBo;
import com.boxhilltravel.manager.domain.bo.SendProposalBo;
import com.boxhilltravel.manager.domain.bo.StaffConvertProposalBo;
import com.boxhilltravel.manager.domain.bo.TmProposalDayBo;
import com.boxhilltravel.manager.domain.bo.TmProposalDaysBo;
import com.boxhilltravel.manager.domain.bo.TmProposalVersionHeaderBo;
import com.boxhilltravel.manager.domain.bo.WithdrawProposalBo;
import com.boxhilltravel.manager.domain.vo.ConvertToOrderResultVo;
import com.boxhilltravel.manager.domain.vo.TmProposalVersionDetailVo;
import com.boxhilltravel.manager.domain.vo.TmProposalVersionSummaryVo;
import com.boxhilltravel.manager.domain.vo.TmProposalWithVersionsVo;
import com.boxhilltravel.manager.service.ITmProposalService;
import com.boxhilltravel.payment.service.TailorMadeProposalAcceptService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.dromara.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Admin tailor-made proposal editor (#142 Step 2).
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class TmProposalServiceImpl implements ITmProposalService {

    private final HolidaysTmProposalMapper proposalMapper;
    private final HolidaysTmProposalVersionMapper versionMapper;
    private final HolidaysTmProposalDayMapper dayMapper;
    private final CustomerContactUsMapper contactUsMapper;
    private final HolidaysOrderMapper orderMapper;
    private final HolidaysTourMapper tourMapper;
    private final HolidaysTourItineraryMapper tourItineraryMapper;
    private final HolidaysTourItineraryActivityMapper tourItineraryActivityMapper;
    private final HolidaysTourServiceItemMapper tourServiceItemMapper;
    private final EnquiryEventRecorder eventRecorder;
    private final TailorMadeProposalAcceptService acceptService;
    private final DepositProperties depositProperties;
    private final TailorMadeProperties tailorMadeProperties;
    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;

    private static final int NOT_DELETED = 0;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CreateProposalBo bo) {
        CustomerContactUs enquiry = requireEnquiry(bo.getEnquiryId());

        HolidaysTmProposal proposal = new HolidaysTmProposal();
        proposal.setEnquiryId(enquiry.getId());
        proposal.setCustomerUserId(enquiry.getCustomerUserId());
        proposal.setTitle(StringUtils.trim(bo.getTitle()));
        proposal.setStatus(TmProposalStatus.DRAFT);
        proposal.setAccessToken(ProposalNoGenerator.generateAccessToken());
        ProposalNoGenerator.insertWithUniqueNo(proposalMapper, proposal);

        HolidaysTmProposalVersion version = new HolidaysTmProposalVersion();
        version.setProposalId(proposal.getId());
        version.setVersionNo(1);
        version.setStatus(TmProposalVersionStatus.DRAFT);
        version.setStartDate(enquiry.getStartDate());
        version.setAdults(enquiry.getAdults() != null ? enquiry.getAdults() : 1);
        version.setChildren(enquiry.getChildren() != null ? enquiry.getChildren() : 0);
        version.setHotelLevel(null);
        version.setCurrency("USD");
        version.setTotalPrice(BigDecimal.ZERO);
        version.setNonRefundableAmount(BigDecimal.ZERO);
        version.setCancellationPolicyCode(CancellationPolicy.current().code());
        version.setValidDays(tailorMadeProperties.getProposalValidDays());
        version.setViewCount(0);
        versionMapper.insert(version);

        eventRecorder.record(enquiry.getId(), "SYSTEM", "Proposal " + proposal.getProposalNo() + " created",
            null, null, LoginHelper.getUserId());
        return proposal.getId();
    }

    @Override
    public List<TmProposalWithVersionsVo> listByEnquiry(Long enquiryId) {
        List<HolidaysTmProposal> proposals = proposalMapper.selectList(Wrappers.lambdaQuery(HolidaysTmProposal.class)
            .eq(HolidaysTmProposal::getEnquiryId, enquiryId)
            .orderByDesc(HolidaysTmProposal::getId));
        if (proposals.isEmpty()) {
            return List.of();
        }
        List<Long> proposalIds = proposals.stream().map(HolidaysTmProposal::getId).toList();
        Map<Long, List<HolidaysTmProposalVersion>> versionsByProposal = versionMapper.selectList(
                Wrappers.lambdaQuery(HolidaysTmProposalVersion.class).in(HolidaysTmProposalVersion::getProposalId, proposalIds))
            .stream().collect(Collectors.groupingBy(HolidaysTmProposalVersion::getProposalId));
        List<Long> orderIds = proposals.stream().map(HolidaysTmProposal::getOrderId).filter(java.util.Objects::nonNull).toList();
        Map<Long, String> orderNos = orderIds.isEmpty() ? Map.of() : orderMapper.selectList(
                Wrappers.lambdaQuery(HolidaysOrder.class).in(HolidaysOrder::getId, orderIds))
            .stream().collect(Collectors.toMap(HolidaysOrder::getId, HolidaysOrder::getOrderNo, (a, b) -> a));

        return proposals.stream().map(proposal -> {
            TmProposalWithVersionsVo vo = new TmProposalWithVersionsVo();
            vo.setId(proposal.getId());
            vo.setProposalNo(proposal.getProposalNo());
            vo.setEnquiryId(proposal.getEnquiryId());
            vo.setCustomerUserId(proposal.getCustomerUserId());
            vo.setTitle(proposal.getTitle());
            vo.setStatus(proposal.getStatus());
            vo.setCurrentVersionId(proposal.getCurrentVersionId());
            vo.setAcceptedVersionId(proposal.getAcceptedVersionId());
            vo.setOrderId(proposal.getOrderId());
            // Map.of() (no orders yet) throws on get(null): a draft proposal has no order
            vo.setOrderNo(proposal.getOrderId() == null ? null : orderNos.get(proposal.getOrderId()));
            vo.setCreateTime(proposal.getCreateTime());
            List<HolidaysTmProposalVersion> versions = versionsByProposal.getOrDefault(proposal.getId(), List.of()).stream()
                .sorted(Comparator.comparing(HolidaysTmProposalVersion::getVersionNo).reversed()).toList();
            vo.setVersions(versions.stream().map(this::toSummaryVo).toList());
            return vo;
        }).toList();
    }

    private TmProposalVersionSummaryVo toSummaryVo(HolidaysTmProposalVersion version) {
        TmProposalVersionSummaryVo vo = new TmProposalVersionSummaryVo();
        vo.setId(version.getId());
        vo.setVersionNo(version.getVersionNo());
        vo.setStatus(version.getStatus());
        vo.setSentTime(version.getSentTime());
        vo.setValidUntil(version.getValidUntil());
        vo.setTotalPrice(version.getTotalPrice());
        vo.setCurrency(version.getCurrency());
        return vo;
    }

    @Override
    public TmProposalVersionDetailVo getVersionDetail(Long versionId) {
        HolidaysTmProposalVersion version = requireVersion(versionId);
        HolidaysTmProposal proposal = proposalMapper.selectById(version.getProposalId());
        List<HolidaysTmProposalDay> days = dayMapper.selectList(Wrappers.lambdaQuery(HolidaysTmProposalDay.class)
            .eq(HolidaysTmProposalDay::getVersionId, versionId)
            .orderByAsc(HolidaysTmProposalDay::getDayNumber));
        return toDetailVo(version, proposal, days);
    }

    private TmProposalVersionDetailVo toDetailVo(HolidaysTmProposalVersion version, HolidaysTmProposal proposal, List<HolidaysTmProposalDay> days) {
        TmProposalVersionDetailVo vo = new TmProposalVersionDetailVo();
        vo.setId(version.getId());
        vo.setProposalId(version.getProposalId());
        vo.setProposalNo(proposal == null ? null : proposal.getProposalNo());
        vo.setEnquiryId(proposal == null ? null : proposal.getEnquiryId());
        vo.setVersionNo(version.getVersionNo());
        vo.setStatus(version.getStatus());
        vo.setBasedOnTourId(version.getBasedOnTourId());
        vo.setStartDate(version.getStartDate());
        vo.setEndDate(version.getEndDate());
        vo.setNights(version.getNights());
        vo.setAdults(version.getAdults());
        vo.setChildren(version.getChildren());
        vo.setHotelLevel(version.getHotelLevel());
        vo.setHotelNotes(version.getHotelNotes());
        vo.setRoomArrangement(version.getRoomArrangement());
        vo.setIntroText(version.getIntroText());
        vo.setInclusions(version.getInclusions());
        vo.setExclusions(version.getExclusions());
        vo.setCurrency(version.getCurrency());
        vo.setTotalPrice(version.getTotalPrice());
        vo.setPricePerPerson(version.getPricePerPerson());
        vo.setNonRefundableAmount(version.getNonRefundableAmount());
        vo.setNonRefundableItems(version.getNonRefundableItems());
        vo.setDepositPerPerson(version.getDepositPerPerson());
        vo.setCancellationPolicyCode(version.getCancellationPolicyCode());
        vo.setValidDays(version.getValidDays());
        vo.setSentTime(version.getSentTime());
        vo.setValidUntil(version.getValidUntil());
        vo.setExpired(version.getValidUntil() != null && version.getValidUntil().isBefore(LocalDateTime.now()));
        vo.setCustomerMessage(version.getCustomerMessage());
        vo.setInternalNote(version.getInternalNote());
        vo.setChangeRequest(version.getChangeRequest());
        vo.setChangeRequestTime(version.getChangeRequestTime());
        vo.setAcceptedTime(version.getAcceptedTime());
        vo.setAcceptedByUserId(version.getAcceptedByUserId());
        vo.setTermsVersion(version.getTermsVersion());
        vo.setViewCount(version.getViewCount());
        vo.setFirstViewedTime(version.getFirstViewedTime());
        vo.setDays(days.stream().map(this::toDayVo).toList());
        return vo;
    }

    private com.boxhilltravel.core.domain.vo.HolidaysTmProposalDayVo toDayVo(HolidaysTmProposalDay day) {
        com.boxhilltravel.core.domain.vo.HolidaysTmProposalDayVo vo = new com.boxhilltravel.core.domain.vo.HolidaysTmProposalDayVo();
        vo.setId(day.getId());
        vo.setVersionId(day.getVersionId());
        vo.setDayNumber(day.getDayNumber());
        vo.setDayDate(day.getDayDate());
        vo.setTitle(day.getTitle());
        vo.setDescription(day.getDescription());
        vo.setFromDestinationId(day.getFromDestinationId());
        vo.setToDestinationId(day.getToDestinationId());
        vo.setMeals(day.getMeals());
        vo.setHotelName(day.getHotelName());
        vo.setHotelLevel(day.getHotelLevel());
        vo.setActivities(day.getActivities());
        vo.setImageUrl(day.getImageUrl());
        vo.setSortOrder(day.getSortOrder());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateVersionHeader(Long versionId, TmProposalVersionHeaderBo bo) {
        HolidaysTmProposalVersion version = requireDraftVersion(versionId);
        version.setBasedOnTourId(bo.getBasedOnTourId());
        version.setStartDate(bo.getStartDate());
        version.setEndDate(bo.getEndDate());
        version.setNights(bo.getNights());
        version.setAdults(bo.getAdults());
        version.setChildren(bo.getChildren() == null ? 0 : bo.getChildren());
        version.setHotelLevel(bo.getHotelLevel());
        version.setHotelNotes(StringUtils.trim(bo.getHotelNotes()));
        version.setRoomArrangement(StringUtils.trim(bo.getRoomArrangement()));
        version.setIntroText(bo.getIntroText());
        version.setInclusions(bo.getInclusions());
        version.setExclusions(bo.getExclusions());
        version.setCurrency(StringUtils.trim(bo.getCurrency()).toUpperCase(java.util.Locale.ROOT));
        version.setTotalPrice(bo.getTotalPrice().setScale(2, RoundingMode.HALF_UP));
        version.setNonRefundableAmount((bo.getNonRefundableAmount() == null ? BigDecimal.ZERO : bo.getNonRefundableAmount()).setScale(2, RoundingMode.HALF_UP));
        version.setNonRefundableItems(bo.getNonRefundableItems() == null ? null : bo.getNonRefundableItems().stream().map(item -> {
            TmProposalNonRefundableItem mapped = new TmProposalNonRefundableItem();
            mapped.setLabel(item.getLabel());
            mapped.setAmount(item.getAmount());
            return mapped;
        }).toList());
        version.setCancellationPolicyCode(StringUtils.blankToDefault(bo.getCancellationPolicyCode(), CancellationPolicy.current().code()));
        version.setValidDays(bo.getValidDays() != null ? bo.getValidDays() : tailorMadeProperties.getProposalValidDays());
        version.setCustomerMessage(bo.getCustomerMessage());
        version.setInternalNote(bo.getInternalNote());
        int travelerCount = version.getAdults() + version.getChildren();
        version.setPricePerPerson(travelerCount > 0 ? version.getTotalPrice().divide(BigDecimal.valueOf(travelerCount), 2, RoundingMode.HALF_UP) : null);
        versionMapper.updateById(version);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void replaceDays(Long versionId, TmProposalDaysBo bo) {
        requireDraftVersion(versionId);
        dayMapper.delete(Wrappers.lambdaQuery(HolidaysTmProposalDay.class).eq(HolidaysTmProposalDay::getVersionId, versionId));
        for (TmProposalDayBo dayBo : bo.getDays()) {
            HolidaysTmProposalDay day = new HolidaysTmProposalDay();
            day.setVersionId(versionId);
            day.setDayNumber(dayBo.getDayNumber());
            day.setDayDate(dayBo.getDayDate());
            day.setTitle(StringUtils.trim(dayBo.getTitle()));
            day.setDescription(dayBo.getDescription());
            day.setFromDestinationId(dayBo.getFromDestinationId());
            day.setToDestinationId(dayBo.getToDestinationId());
            day.setMeals(dayBo.getMeals());
            day.setHotelName(StringUtils.trim(dayBo.getHotelName()));
            day.setHotelLevel(dayBo.getHotelLevel());
            day.setActivities(dayBo.getActivities() == null ? null : dayBo.getActivities().stream().map(a -> {
                TmProposalDayActivity activity = new TmProposalDayActivity();
                activity.setTitle(a.getTitle());
                activity.setSubtitle(a.getSubtitle());
                activity.setDescription(a.getDescription());
                activity.setIcon(a.getIcon());
                return activity;
            }).toList());
            day.setImageUrl(dayBo.getImageUrl());
            day.setSortOrder(dayBo.getSortOrder() != null ? dayBo.getSortOrder() : dayBo.getDayNumber());
            dayMapper.insert(day);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void copyFromTour(Long versionId, CopyFromTourBo bo) {
        HolidaysTmProposalVersion version = requireDraftVersion(versionId);
        HolidaysTour tour = tourMapper.selectById(bo.getTourId());
        if (tour == null) {
            throw new ServiceException("Tour not found");
        }
        List<HolidaysTmProposalDay> existingDays = dayMapper.selectList(Wrappers.lambdaQuery(HolidaysTmProposalDay.class)
            .eq(HolidaysTmProposalDay::getVersionId, versionId)
            .orderByDesc(HolidaysTmProposalDay::getDayNumber));
        int offset = 0;
        if (bo.isReplace()) {
            dayMapper.delete(Wrappers.lambdaQuery(HolidaysTmProposalDay.class).eq(HolidaysTmProposalDay::getVersionId, versionId));
        } else if (!existingDays.isEmpty()) {
            offset = existingDays.getFirst().getDayNumber();
        }

        List<HolidaysTourItinerary> itineraries = tourItineraryMapper.selectList(Wrappers.lambdaQuery(HolidaysTourItinerary.class)
            .eq(HolidaysTourItinerary::getTourId, bo.getTourId())
            .orderByAsc(HolidaysTourItinerary::getDayNumber));
        for (int i = 0; i < itineraries.size(); i++) {
            HolidaysTourItinerary itinerary = itineraries.get(i);
            int dayNumber = offset + i + 1;
            HolidaysTmProposalDay day = new HolidaysTmProposalDay();
            day.setVersionId(versionId);
            day.setDayNumber(dayNumber);
            day.setDayDate(bo.getStartDate() != null ? bo.getStartDate().plusDays(dayNumber - 1L) : null);
            day.setTitle(itinerary.getTitle());
            day.setDescription(itinerary.getDescription());
            day.setFromDestinationId(itinerary.getFromDestinationId() == null ? null : itinerary.getFromDestinationId().longValue());
            day.setToDestinationId(itinerary.getToDestinationId() == null ? null : itinerary.getToDestinationId().longValue());
            day.setMeals(itinerary.getMeals());
            day.setSortOrder(dayNumber);
            List<HolidaysTourItineraryActivity> activities = tourItineraryActivityMapper.selectList(
                Wrappers.lambdaQuery(HolidaysTourItineraryActivity.class)
                    .eq(HolidaysTourItineraryActivity::getItineraryId, itinerary.getId())
                    .orderByAsc(HolidaysTourItineraryActivity::getSortOrder));
            day.setActivities(activities.stream().map(a -> {
                TmProposalDayActivity activity = new TmProposalDayActivity();
                activity.setTitle(a.getTitle());
                activity.setSubtitle(a.getSubtitle());
                activity.setDescription(a.getDescription());
                activity.setIcon(a.getActivityIcon());
                return activity;
            }).toList());
            dayMapper.insert(day);
        }

        List<HolidaysTourServiceItem> serviceItems = tourServiceItemMapper.selectList(Wrappers.lambdaQuery(HolidaysTourServiceItem.class)
            .eq(HolidaysTourServiceItem::getTourId, bo.getTourId())
            .orderByAsc(HolidaysTourServiceItem::getSortOrder));
        version.setInclusions(serviceItems.stream().filter(item -> item.getItemType() != null && item.getItemType() == 1L)
            .map(HolidaysTourServiceItem::getContent).toList());
        version.setExclusions(serviceItems.stream().filter(item -> item.getItemType() != null && item.getItemType() == 2L)
            .map(HolidaysTourServiceItem::getContent).toList());
        version.setBasedOnTourId(bo.getTourId());
        versionMapper.updateById(version);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createNewVersion(Long proposalId) {
        HolidaysTmProposal proposal = requireProposal(proposalId);
        List<HolidaysTmProposalVersion> versions = versionMapper.selectList(Wrappers.lambdaQuery(HolidaysTmProposalVersion.class)
            .eq(HolidaysTmProposalVersion::getProposalId, proposalId)
            .orderByDesc(HolidaysTmProposalVersion::getVersionNo));
        if (versions.isEmpty()) {
            throw new ServiceException("Proposal has no versions");
        }
        HolidaysTmProposalVersion latest = versions.getFirst();
        // Avoid piling up abandoned drafts: reuse the existing one if the latest version is
        // already a draft rather than editing nothing yet.
        if (TmProposalVersionStatus.DRAFT.equals(latest.getStatus())) {
            return latest.getId();
        }

        HolidaysTmProposalVersion copy = new HolidaysTmProposalVersion();
        copy.setProposalId(proposalId);
        copy.setVersionNo(latest.getVersionNo() + 1);
        copy.setStatus(TmProposalVersionStatus.DRAFT);
        copy.setBasedOnTourId(latest.getBasedOnTourId());
        copy.setStartDate(latest.getStartDate());
        copy.setEndDate(latest.getEndDate());
        copy.setNights(latest.getNights());
        copy.setAdults(latest.getAdults());
        copy.setChildren(latest.getChildren());
        copy.setHotelLevel(latest.getHotelLevel());
        copy.setHotelNotes(latest.getHotelNotes());
        copy.setRoomArrangement(latest.getRoomArrangement());
        copy.setIntroText(latest.getIntroText());
        copy.setInclusions(latest.getInclusions());
        copy.setExclusions(latest.getExclusions());
        copy.setCurrency(latest.getCurrency());
        copy.setTotalPrice(latest.getTotalPrice());
        copy.setPricePerPerson(latest.getPricePerPerson());
        copy.setNonRefundableAmount(latest.getNonRefundableAmount());
        copy.setNonRefundableItems(latest.getNonRefundableItems());
        copy.setCancellationPolicyCode(latest.getCancellationPolicyCode());
        copy.setValidDays(latest.getValidDays());
        copy.setCustomerMessage(latest.getCustomerMessage());
        copy.setInternalNote(latest.getInternalNote());
        copy.setViewCount(0);
        versionMapper.insert(copy);

        List<HolidaysTmProposalDay> days = dayMapper.selectList(Wrappers.lambdaQuery(HolidaysTmProposalDay.class)
            .eq(HolidaysTmProposalDay::getVersionId, latest.getId()));
        for (HolidaysTmProposalDay source : days) {
            HolidaysTmProposalDay copyDay = new HolidaysTmProposalDay();
            copyDay.setVersionId(copy.getId());
            copyDay.setDayNumber(source.getDayNumber());
            copyDay.setDayDate(source.getDayDate());
            copyDay.setTitle(source.getTitle());
            copyDay.setDescription(source.getDescription());
            copyDay.setFromDestinationId(source.getFromDestinationId());
            copyDay.setToDestinationId(source.getToDestinationId());
            copyDay.setMeals(source.getMeals());
            copyDay.setHotelName(source.getHotelName());
            copyDay.setHotelLevel(source.getHotelLevel());
            copyDay.setActivities(source.getActivities());
            copyDay.setImageUrl(source.getImageUrl());
            copyDay.setSortOrder(source.getSortOrder());
            dayMapper.insert(copyDay);
        }

        eventRecorder.record(proposal.getEnquiryId(), "SYSTEM",
            "Proposal " + proposal.getProposalNo() + " v" + copy.getVersionNo() + " drafted (revision of v" + latest.getVersionNo() + ")",
            null, null, LoginHelper.getUserId());
        return copy.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void send(Long versionId, SendProposalBo bo) {
        HolidaysTmProposalVersion version = requireDraftVersion(versionId);
        HolidaysTmProposal proposal = requireProposal(version.getProposalId());
        CustomerContactUs enquiry = requireEnquiry(proposal.getEnquiryId());
        validateBeforeSend(version, proposal, enquiry);

        HolidaysTmProposalVersion previouslySent = versionMapper.selectOne(Wrappers.lambdaQuery(HolidaysTmProposalVersion.class)
            .eq(HolidaysTmProposalVersion::getProposalId, proposal.getId())
            .eq(HolidaysTmProposalVersion::getStatus, TmProposalVersionStatus.SENT));
        if (previouslySent != null) {
            previouslySent.setStatus(TmProposalVersionStatus.SUPERSEDED);
            versionMapper.updateById(previouslySent);
        }

        LocalDateTime now = LocalDateTime.now();
        int validDays = version.getValidDays() != null ? version.getValidDays() : tailorMadeProperties.getProposalValidDays();
        version.setStatus(TmProposalVersionStatus.SENT);
        version.setSentTime(now);
        version.setValidDays(validDays);
        version.setValidUntil(now.plusDays(validDays));
        version.setDepositPerPerson(tailorMadeProperties.getDepositPerPerson() != null
            ? tailorMadeProperties.getDepositPerPerson() : depositProperties.getPerPersonAmount());
        versionMapper.updateById(version);

        proposal.setStatus(TmProposalStatus.SENT);
        proposal.setCurrentVersionId(version.getId());
        proposalMapper.updateById(proposal);

        String fromStatus = StringUtils.blankToDefault(enquiry.getPipelineStatus(), EnquiryPipelineStatus.NEW.name());
        contactUsMapper.update(null, Wrappers.lambdaUpdate(CustomerContactUs.class)
            .set(CustomerContactUs::getPipelineStatus, EnquiryPipelineStatus.PROPOSAL_SENT.name())
            .set(CustomerContactUs::getUpdateTime, now)
            .eq(CustomerContactUs::getId, enquiry.getId()));
        eventRecorder.record(enquiry.getId(), "SYSTEM",
            "Proposal " + proposal.getProposalNo() + " v" + version.getVersionNo() + " sent, valid until " + version.getValidUntil(),
            fromStatus, EnquiryPipelineStatus.PROPOSAL_SENT.name(), LoginHelper.getUserId());

        if (bo.isSendEmail()) {
            sendProposalEmail(enquiry, proposal, version, bo.getMessage());
        }
    }

    private void validateBeforeSend(HolidaysTmProposalVersion version, HolidaysTmProposal proposal, CustomerContactUs enquiry) {
        long dayCount = dayMapper.selectCount(Wrappers.lambdaQuery(HolidaysTmProposalDay.class).eq(HolidaysTmProposalDay::getVersionId, version.getId()));
        if (dayCount == 0) {
            throw new ServiceException("Add at least one day before sending");
        }
        if (version.getTotalPrice() == null || version.getTotalPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("Total price must be greater than zero");
        }
        BigDecimal nonRefundable = version.getNonRefundableAmount() == null ? BigDecimal.ZERO : version.getNonRefundableAmount();
        if (nonRefundable.compareTo(version.getTotalPrice()) > 0) {
            throw new ServiceException("Non-refundable amount cannot exceed the total price");
        }
        BigDecimal itemsSum = version.getNonRefundableItems() == null ? BigDecimal.ZERO : version.getNonRefundableItems().stream()
            .map(item -> item.getAmount() == null ? BigDecimal.ZERO : item.getAmount())
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (itemsSum.setScale(2, RoundingMode.HALF_UP).compareTo(nonRefundable.setScale(2, RoundingMode.HALF_UP)) != 0) {
            throw new ServiceException("Non-refundable amount must equal the sum of the non-refundable items");
        }
        if (StringUtils.isBlank(version.getHotelLevel())) {
            throw new ServiceException("Hotel level is required before sending");
        }
        if (version.getStartDate() == null || version.getStartDate().isBefore(LocalDate.now())) {
            throw new ServiceException("Start date must be today or later");
        }
        if (StringUtils.isBlank(enquiry.getEmailAddress()) && enquiry.getCustomerUserId() == null && proposal.getCustomerUserId() == null) {
            throw new ServiceException("This enquiry has no email address and no linked customer account");
        }
    }

    private void sendProposalEmail(CustomerContactUs enquiry, HolidaysTmProposal proposal, HolidaysTmProposalVersion version, String message) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || StringUtils.isBlank(enquiry.getEmailAddress())) {
            return;
        }
        try {
            String siteBase = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/");
            String openLink = siteBase + "tailor-made/proposal/" + proposal.getProposalNo() + "/" + proposal.getAccessToken();
            String signedInLink = siteBase + "account/trips/" + proposal.getProposalNo();
            boolean hasAccount = enquiry.getCustomerUserId() != null || proposal.getCustomerUserId() != null;
            StringBuilder html = new StringBuilder();
            html.append("<p>Hi ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(enquiry.getFullName(), "there"))).append(",</p>");
            html.append("<p>Here is your tailor-made trip proposal: <strong>").append(HtmlUtils.htmlEscape(proposal.getTitle())).append("</strong> (version ").append(version.getVersionNo()).append(").</p>");
            if (StringUtils.isNotBlank(message)) {
                html.append("<p>").append(HtmlUtils.htmlEscape(message)).append("</p>");
            }
            html.append("<p>Total: <strong>").append(version.getTotalPrice()).append(' ').append(HtmlUtils.htmlEscape(version.getCurrency())).append("</strong>.</p>");
            html.append("<p>This proposal is valid until <strong>").append(version.getValidUntil()).append("</strong>.</p>");
            html.append("<p><a href=\"").append(openLink).append("\">View your proposal</a> - no sign-in needed. Sign in only when you're ready to accept.</p>");
            if (!hasAccount) {
                html.append("<p>Ready to book? <a href=\"").append(siteBase).append("register?email=").append(enquiry.getEmailAddress())
                    .append("\">create a free account</a> with this email address, then visit <a href=\"").append(signedInLink).append("\">your trip page</a> to accept.</p>");
            }
            html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
            MailBuilder.of()
                .to(enquiry.getEmailAddress())
                .subject("Your tailor-made trip proposal: " + proposal.getTitle())
                .html(html.toString())
                .send();
        } catch (Exception ex) {
            log.warn("Failed to send the proposal-sent email, versionId={}", version.getId(), ex);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void extend(Long versionId, ExtendProposalBo bo) {
        HolidaysTmProposalVersion version = requireVersion(versionId);
        if (!TmProposalVersionStatus.SENT.equals(version.getStatus())) {
            throw new ServiceException("Only a sent version can be extended");
        }
        LocalDateTime base = version.getValidUntil() != null ? version.getValidUntil() : LocalDateTime.now();
        version.setValidUntil(base.plusDays(bo.getDays()));
        versionMapper.updateById(version);

        HolidaysTmProposal proposal = requireProposal(version.getProposalId());
        eventRecorder.record(proposal.getEnquiryId(), "SYSTEM",
            "Proposal " + proposal.getProposalNo() + " v" + version.getVersionNo() + " extended by " + bo.getDays()
                + " day(s), now valid until " + version.getValidUntil() + ": " + bo.getNote(),
            null, null, LoginHelper.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(Long proposalId, WithdrawProposalBo bo) {
        HolidaysTmProposal proposal = requireProposal(proposalId);
        if (TmProposalStatus.ACCEPTED.equals(proposal.getStatus())) {
            throw new ServiceException("An accepted proposal cannot be withdrawn");
        }
        if (TmProposalStatus.WITHDRAWN.equals(proposal.getStatus())) {
            throw new ServiceException("This proposal has already been withdrawn");
        }
        proposal.setStatus(TmProposalStatus.WITHDRAWN);
        proposalMapper.updateById(proposal);
        eventRecorder.record(proposal.getEnquiryId(), "SYSTEM",
            "Proposal " + proposal.getProposalNo() + " withdrawn: " + bo.getNote(), null, null, LoginHelper.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConvertToOrderResultVo convertToOrder(Long versionId, StaffConvertProposalBo bo) {
        HolidaysTmProposalVersion version = requireVersion(versionId);
        TailorMadeProposalAcceptService.AcceptResult result = acceptService.accept(
            version.getProposalId(), version.getVersionNo(), bo.getPaymentPlan(), null, null, bo.getNote());
        ConvertToOrderResultVo vo = new ConvertToOrderResultVo();
        vo.setOrderId(result.orderId());
        vo.setOrderNo(result.orderNo());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int sendExpiryReminders(int daysBeforeExpiry) {
        LocalDateTime now = LocalDateTime.now();
        List<HolidaysTmProposalVersion> dueSoon = versionMapper.selectList(Wrappers.lambdaQuery(HolidaysTmProposalVersion.class)
            .eq(HolidaysTmProposalVersion::getStatus, TmProposalVersionStatus.SENT)
            .isNull(HolidaysTmProposalVersion::getReminderSentTime)
            .isNotNull(HolidaysTmProposalVersion::getValidUntil)
            .gt(HolidaysTmProposalVersion::getValidUntil, now)
            .le(HolidaysTmProposalVersion::getValidUntil, now.plusDays(daysBeforeExpiry)));
        int sent = 0;
        for (HolidaysTmProposalVersion version : dueSoon) {
            try {
                HolidaysTmProposal proposal = proposalMapper.selectById(version.getProposalId());
                if (proposal == null) {
                    continue;
                }
                CustomerContactUs enquiry = contactUsMapper.selectOne(Wrappers.lambdaQuery(CustomerContactUs.class)
                    .eq(CustomerContactUs::getId, proposal.getEnquiryId())
                    .eq(CustomerContactUs::getDeleted, NOT_DELETED));
                if (enquiry != null && sendReminderEmail(enquiry, proposal, version)) {
                    sent++;
                }
                version.setReminderSentTime(now);
                versionMapper.updateById(version);
            } catch (Exception ex) {
                log.error("Failed to send a proposal expiry reminder, versionId={}", version.getId(), ex);
            }
        }
        return sent;
    }

    private boolean sendReminderEmail(CustomerContactUs enquiry, HolidaysTmProposal proposal, HolidaysTmProposalVersion version) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || StringUtils.isBlank(enquiry.getEmailAddress())) {
            return false;
        }
        String link = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/") + "account/trips/" + proposal.getProposalNo();
        String html = "<p>Hi " + HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(enquiry.getFullName(), "there")) + ",</p>"
            + "<p>Your tailor-made trip proposal <strong>" + HtmlUtils.htmlEscape(proposal.getTitle())
            + "</strong> is valid until <strong>" + version.getValidUntil() + "</strong>.</p>"
            + "<p><a href=\"" + link + "\">View and accept your proposal</a></p>"
            + "<p>Best regards,<br>BoxHillTravel Team</p>";
        MailBuilder.of().to(enquiry.getEmailAddress()).subject("Your proposal is expiring soon: " + proposal.getTitle()).html(html).send();
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireOverdueProposals() {
        LocalDateTime now = LocalDateTime.now();
        List<HolidaysTmProposalVersion> overdue = versionMapper.selectList(Wrappers.lambdaQuery(HolidaysTmProposalVersion.class)
            .eq(HolidaysTmProposalVersion::getStatus, TmProposalVersionStatus.SENT)
            .isNotNull(HolidaysTmProposalVersion::getValidUntil)
            .lt(HolidaysTmProposalVersion::getValidUntil, now));
        int expired = 0;
        for (HolidaysTmProposalVersion version : overdue) {
            try {
                version.setStatus(TmProposalVersionStatus.EXPIRED);
                versionMapper.updateById(version);
                HolidaysTmProposal proposal = proposalMapper.selectById(version.getProposalId());
                if (proposal != null) {
                    if (TmProposalStatus.SENT.equals(proposal.getStatus())) {
                        proposal.setStatus(TmProposalStatus.EXPIRED);
                        proposalMapper.updateById(proposal);
                    }
                    // Expiring a proposal never auto-closes the enquiry - staff follow up and
                    // either extend it, send a new version, or mark the enquiry LOST themselves.
                    eventRecorder.record(proposal.getEnquiryId(), "SYSTEM",
                        "Proposal " + proposal.getProposalNo() + " v" + version.getVersionNo() + " expired", null, null, null);
                }
                expired++;
            } catch (Exception ex) {
                log.error("Failed to expire a proposal version, versionId={}", version.getId(), ex);
            }
        }
        return expired;
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private CustomerContactUs requireEnquiry(Long id) {
        CustomerContactUs enquiry = contactUsMapper.selectOne(Wrappers.lambdaQuery(CustomerContactUs.class)
            .eq(CustomerContactUs::getId, id)
            .eq(CustomerContactUs::getDeleted, NOT_DELETED));
        if (enquiry == null) {
            throw new ServiceException("Enquiry not found");
        }
        return enquiry;
    }

    private HolidaysTmProposal requireProposal(Long id) {
        HolidaysTmProposal proposal = proposalMapper.selectById(id);
        if (proposal == null) {
            throw new ServiceException("Proposal not found");
        }
        return proposal;
    }

    private HolidaysTmProposalVersion requireVersion(Long id) {
        HolidaysTmProposalVersion version = versionMapper.selectById(id);
        if (version == null) {
            throw new ServiceException("Proposal version not found");
        }
        return version;
    }

    private HolidaysTmProposalVersion requireDraftVersion(Long id) {
        HolidaysTmProposalVersion version = requireVersion(id);
        if (!TmProposalVersionStatus.DRAFT.equals(version.getStatus())) {
            throw new ServiceException("Only a draft version can be edited");
        }
        return version;
    }

}
