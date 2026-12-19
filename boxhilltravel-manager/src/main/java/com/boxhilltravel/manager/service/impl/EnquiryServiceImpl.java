package com.boxhilltravel.manager.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.boxhilltravel.core.config.TailorMadeProperties;
import com.boxhilltravel.core.constant.EnquiryPipelineStatus;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysTour;
import com.boxhilltravel.core.domain.vo.CustomerContactUsVo;
import com.boxhilltravel.core.domain.vo.HolidaysEnquiryNoteVo;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysEnquiryNoteMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.payment.domain.TailorMadeOrderRequest;
import com.boxhilltravel.payment.service.TailorMadeOrderFactory;
import com.boxhilltravel.manager.domain.bo.ConvertEnquiryToOrderBo;
import com.boxhilltravel.manager.domain.bo.EnquiryAssignBo;
import com.boxhilltravel.manager.domain.bo.EnquiryBo;
import com.boxhilltravel.manager.domain.bo.EnquiryNoteBo;
import com.boxhilltravel.manager.domain.bo.EnquiryStatusBo;
import com.boxhilltravel.manager.domain.bo.EnquiryUpdateBo;
import com.boxhilltravel.manager.domain.vo.ConvertToOrderResultVo;
import com.boxhilltravel.manager.domain.vo.EnquiryDetailVo;
import com.boxhilltravel.manager.domain.vo.EnquiryListVo;
import com.boxhilltravel.manager.domain.vo.EnquirySummaryVo;
import com.boxhilltravel.manager.domain.vo.StaffOptionVo;
import com.boxhilltravel.manager.service.IEnquiryService;
import com.boxhilltravel.manager.service.ITmProposalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.constant.SystemConstants;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.enums.UserType;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.satoken.utils.LoginHelper;
import org.dromara.system.domain.SysUser;
import org.dromara.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Admin tailor-made enquiry pipeline service implementation (#142 Step 1).
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class EnquiryServiceImpl implements IEnquiryService {

    private static final int NOT_DELETED = 0;
    private static final Set<String> CONTACT_LOGGING_NOTE_TYPES = Set.of("CALL", "EMAIL", "WHATSAPP");

    private final CustomerContactUsMapper contactUsMapper;
    private final HolidaysEnquiryNoteMapper noteMapper;
    private final EnquiryEventRecorder eventRecorder;
    private final HolidaysTourMapper tourMapper;
    private final HolidaysOrderMapper orderMapper;
    private final SysUserMapper userMapper;
    private final TailorMadeProperties tailorMadeProperties;
    private final TailorMadeOrderFactory orderFactory;
    private final ITmProposalService tmProposalService;

    @Override
    public PageResult<EnquiryListVo> queryPageList(EnquiryBo bo, PageQuery pageQuery) {
        Page<CustomerContactUsVo> page = contactUsMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        List<EnquiryListVo> rows = page.getRecords().stream().map(this::toListVo).toList();
        enrichTourNames(rows);
        enrichOrderNos(rows);
        return PageResult.build(rows, page.getTotal());
    }

    @Override
    public EnquirySummaryVo querySummary(EnquiryBo bo) {
        // Counts group by status under every other active filter, but ignore the status filter
        // itself - the pipeline board needs every column's count, not just the selected one.
        EnquiryBo summaryFilter = copyWithoutStatusFilter(bo);
        List<CustomerContactUs> rows = contactUsMapper.selectList(buildEntityWrapper(summaryFilter));
        Map<String, Long> counts = rows.stream()
            .collect(Collectors.groupingBy(row -> StringUtils.blankToDefault(row.getPipelineStatus(), EnquiryPipelineStatus.NEW.name()),
                Collectors.counting()));
        EnquirySummaryVo vo = new EnquirySummaryVo();
        vo.setCountsByStatus(counts);
        vo.setTotal(rows.size());
        return vo;
    }

    @Override
    public EnquiryDetailVo queryById(Long id) {
        CustomerContactUsVo vo = contactUsMapper.selectVoOne(Wrappers.lambdaQuery(CustomerContactUs.class)
            .eq(CustomerContactUs::getId, id)
            .eq(CustomerContactUs::getDeleted, NOT_DELETED));
        if (vo == null) {
            throw new ServiceException("Enquiry not found");
        }
        EnquiryDetailVo detail = new EnquiryDetailVo();
        detail.setId(vo.getId());
        detail.setCreateTime(vo.getCreateTime());
        detail.setEnquiryCategory(vo.getEnquiryCategory());
        detail.setPipelineStatus(vo.getPipelineStatus());
        detail.setFullName(vo.getFullName());
        detail.setEmailAddress(vo.getEmailAddress());
        detail.setPhoneNumber(vo.getPhoneNumber());
        detail.setMessage(vo.getMessage());
        detail.setEnquiryType(vo.getEnquiryType());
        detail.setReplyChannel(vo.getReplyChannel());
        detail.setDestination(vo.getDestination());
        detail.setTourId(vo.getTourId());
        detail.setTravelWhen(vo.getTravelWhen());
        detail.setStartDate(vo.getStartDate());
        detail.setAdults(vo.getAdults());
        detail.setChildren(vo.getChildren());
        detail.setBudgetPerPerson(vo.getBudgetPerPerson());
        detail.setSourcePage(vo.getSourcePage());
        detail.setAssigneeId(vo.getAssigneeId());
        detail.setAssigneeName(vo.getAssigneeName());
        detail.setCustomerUserId(vo.getCustomerUserId());
        detail.setLastContactTime(vo.getLastContactTime());
        detail.setNextFollowUp(vo.getNextFollowUp());
        detail.setLostReason(vo.getLostReason());
        detail.setLostNote(vo.getLostNote());
        detail.setOrderId(vo.getOrderId());
        if (vo.getTourId() != null) {
            HolidaysTour tour = tourMapper.selectById(vo.getTourId());
            detail.setTourName(tour == null ? null : tour.getName());
        }
        if (vo.getCustomerUserId() != null) {
            SysUser customer = userMapper.selectById(vo.getCustomerUserId());
            if (customer != null) {
                detail.setCustomerName(customer.getNickName());
                detail.setCustomerEmail(customer.getEmail());
            }
        }
        if (vo.getOrderId() != null) {
            HolidaysOrder order = orderMapper.selectById(vo.getOrderId());
            if (order != null) {
                detail.setOrderNo(order.getOrderNo());
                detail.setOrderStatus(order.getStatus());
            }
        }
        detail.setNotes(noteMapper.selectVoList(Wrappers.lambdaQuery(com.boxhilltravel.core.domain.HolidaysEnquiryNote.class)
            .eq(com.boxhilltravel.core.domain.HolidaysEnquiryNote::getEnquiryId, id)
            .orderByAsc(com.boxhilltravel.core.domain.HolidaysEnquiryNote::getCreateTime)
            .orderByAsc(com.boxhilltravel.core.domain.HolidaysEnquiryNote::getId)));
        detail.setProposals(tmProposalService.listByEnquiry(id));
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, EnquiryStatusBo bo) {
        CustomerContactUs enquiry = requireEnquiry(id);
        EnquiryPipelineStatus current = EnquiryPipelineStatus.fromValue(
            StringUtils.blankToDefault(enquiry.getPipelineStatus(), EnquiryPipelineStatus.NEW.name()));
        EnquiryPipelineStatus target = EnquiryPipelineStatus.fromValue(bo.getStatus());
        EnquiryPipelineStatus.validateStaffMove(current, target);
        if (target == EnquiryPipelineStatus.LOST) {
            if (StringUtils.isBlank(bo.getLostReason())) {
                throw new ServiceException("A lost reason is required");
            }
            if ("OTHER".equals(bo.getLostReason()) && StringUtils.isBlank(bo.getLostNote())) {
                throw new ServiceException("A note is required when the lost reason is Other");
            }
        }
        contactUsMapper.update(null, Wrappers.lambdaUpdate(CustomerContactUs.class)
            .set(CustomerContactUs::getPipelineStatus, target.name())
            .set(CustomerContactUs::getLostReason, target == EnquiryPipelineStatus.LOST ? bo.getLostReason() : null)
            .set(CustomerContactUs::getLostNote, target == EnquiryPipelineStatus.LOST ? StringUtils.trim(bo.getLostNote()) : null)
            .set(CustomerContactUs::getUpdateTime, LocalDateTime.now())
            .eq(CustomerContactUs::getId, id));
        String content = StringUtils.isNotBlank(bo.getNote()) ? bo.getNote() : "Status changed to " + target;
        eventRecorder.record(id, "STATUS", content, current.name(), target.name(), LoginHelper.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assign(Long id, Long assigneeId) {
        requireEnquiry(id);
        doAssign(id, assigneeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bulkAssign(EnquiryAssignBo bo) {
        if (bo.getIds() == null || bo.getIds().isEmpty()) {
            throw new ServiceException("No enquiries selected");
        }
        for (Long id : bo.getIds()) {
            doAssign(id, bo.getAssigneeId());
        }
    }

    private void doAssign(Long id, Long assigneeId) {
        contactUsMapper.update(null, Wrappers.lambdaUpdate(CustomerContactUs.class)
            .set(CustomerContactUs::getAssigneeId, assigneeId)
            .set(CustomerContactUs::getUpdateTime, LocalDateTime.now())
            .eq(CustomerContactUs::getId, id)
            .eq(CustomerContactUs::getDeleted, NOT_DELETED));
        String name = null;
        if (assigneeId != null) {
            SysUser staff = userMapper.selectById(assigneeId);
            name = staff == null ? ("#" + assigneeId) : staff.getNickName();
        }
        eventRecorder.record(id, "SYSTEM", assigneeId == null ? "Unassigned" : "Assigned to " + name,
            null, null, LoginHelper.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, EnquiryUpdateBo bo) {
        CustomerContactUs enquiry = requireEnquiry(id);
        if (bo.getTourId() != null && tourMapper.selectById(bo.getTourId()) == null) {
            throw new ServiceException("Tour not found");
        }
        if (bo.getCustomerUserId() != null) {
            requireCustomerAccount(bo.getCustomerUserId());
        }
        enquiry.setDestination(StringUtils.trim(bo.getDestination()));
        enquiry.setTourId(bo.getTourId());
        enquiry.setTravelWhen(StringUtils.trim(bo.getTravelWhen()));
        enquiry.setStartDate(bo.getStartDate());
        enquiry.setAdults(bo.getAdults());
        enquiry.setChildren(bo.getChildren());
        enquiry.setBudgetPerPerson(StringUtils.trim(bo.getBudgetPerPerson()));
        enquiry.setReplyChannel(StringUtils.blankToDefault(bo.getReplyChannel(), null));
        enquiry.setNextFollowUp(bo.getNextFollowUp());
        if (bo.getCustomerUserId() != null) {
            enquiry.setCustomerUserId(bo.getCustomerUserId());
        }
        enquiry.setUpdateTime(LocalDateTime.now());
        contactUsMapper.updateById(enquiry);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addNote(Long id, EnquiryNoteBo bo) {
        requireEnquiry(id);
        Long actorUserId = LoginHelper.getUserId();
        eventRecorder.record(id, bo.getNoteType(), bo.getContent(), null, null, actorUserId);
        if (CONTACT_LOGGING_NOTE_TYPES.contains(bo.getNoteType())) {
            contactUsMapper.update(null, Wrappers.lambdaUpdate(CustomerContactUs.class)
                .set(CustomerContactUs::getLastContactTime, LocalDateTime.now())
                .set(CustomerContactUs::getUpdateTime, LocalDateTime.now())
                .eq(CustomerContactUs::getId, id));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ConvertToOrderResultVo convertToOrder(Long id, ConvertEnquiryToOrderBo bo) {
        CustomerContactUs enquiry = requireEnquiry(id);
        SysUser customer = resolveCustomer(bo);

        TailorMadeOrderRequest request = new TailorMadeOrderRequest();
        request.setEnquiryId(enquiry.getId());
        request.setCustomer(customer);
        request.setTourId(bo.getTourId());
        request.setTripTitle(bo.getTripTitle());
        request.setStartDate(bo.getStartDate());
        request.setEndDate(bo.getEndDate());
        request.setTravelerCount(bo.getTravelerCount());
        request.setCurrency(bo.getCurrency());
        request.setTotalAmount(bo.getTotalAmount());
        request.setNonRefundableAmount(bo.getNonRefundableAmount());
        request.setPaymentPlanRequested(bo.getPaymentPlan());
        int paymentDeadlineDays = bo.getPaymentDeadlineDays() != null ? bo.getPaymentDeadlineDays() : tailorMadeProperties.getPaymentDeadlineDays();
        request.setPaymentDeadline(LocalDateTime.now().plusDays(paymentDeadlineDays));
        request.setContactName(bo.getContactName());
        request.setContactEmail(bo.getContactEmail());
        request.setContactPhone(bo.getContactPhone());
        request.setRemark(bo.getRemark());
        // Set to true when the customer accepts online (Step 2) or pays; a staff-typed
        // conversion still needs the customer to accept terms at payment.
        request.setTermsAccepted(false);

        TailorMadeOrderFactory.Result result = orderFactory.createOrder(enquiry, request);

        ConvertToOrderResultVo vo = new ConvertToOrderResultVo();
        vo.setOrderId(result.orderId());
        vo.setOrderNo(result.orderNo());
        return vo;
    }

    @Override
    public List<StaffOptionVo> staffOptions() {
        List<SysUser> staff = userMapper.selectList(Wrappers.lambdaQuery(SysUser.class)
            .eq(SysUser::getUserType, UserType.SYS_USER.getUserType())
            .eq(SysUser::getStatus, SystemConstants.NORMAL)
            .eq(SysUser::getDelFlag, SystemConstants.NORMAL)
            .orderByAsc(SysUser::getNickName));
        return staff.stream().map(user -> {
            StaffOptionVo vo = new StaffOptionVo();
            vo.setUserId(user.getUserId());
            vo.setNickName(user.getNickName());
            return vo;
        }).toList();
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private CustomerContactUs requireEnquiry(Long id) {
        if (id == null) {
            throw new ServiceException("Enquiry id is required");
        }
        CustomerContactUs enquiry = contactUsMapper.selectOne(Wrappers.lambdaQuery(CustomerContactUs.class)
            .eq(CustomerContactUs::getId, id)
            .eq(CustomerContactUs::getDeleted, NOT_DELETED));
        if (enquiry == null) {
            throw new ServiceException("Enquiry not found");
        }
        return enquiry;
    }

    private SysUser resolveCustomer(ConvertEnquiryToOrderBo bo) {
        if (bo.getCustomerUserId() != null) {
            return requireCustomerAccount(bo.getCustomerUserId());
        }
        SysUser byEmail = userMapper.selectOne(Wrappers.lambdaQuery(SysUser.class)
            .eq(SysUser::getEmail, StringUtils.trim(bo.getContactEmail()))
            .eq(SysUser::getUserType, UserType.APP_USER.getUserType())
            .eq(SysUser::getDelFlag, SystemConstants.NORMAL));
        if (byEmail == null) {
            throw new ServiceException("No customer account found for " + bo.getContactEmail()
                + ". Ask the customer to register on the website first, then try converting again.");
        }
        return byEmail;
    }

    private SysUser requireCustomerAccount(Long customerUserId) {
        SysUser user = userMapper.selectOne(Wrappers.lambdaQuery(SysUser.class)
            .eq(SysUser::getUserId, customerUserId)
            .eq(SysUser::getUserType, UserType.APP_USER.getUserType())
            .eq(SysUser::getDelFlag, SystemConstants.NORMAL));
        if (user == null) {
            throw new ServiceException("Customer account not found");
        }
        return user;
    }

    private EnquiryListVo toListVo(CustomerContactUsVo vo) {
        EnquiryListVo row = new EnquiryListVo();
        row.setId(vo.getId());
        row.setCreateTime(vo.getCreateTime());
        row.setEnquiryCategory(vo.getEnquiryCategory());
        row.setPipelineStatus(vo.getPipelineStatus());
        row.setFullName(vo.getFullName());
        row.setEmailAddress(vo.getEmailAddress());
        row.setPhoneNumber(vo.getPhoneNumber());
        row.setReplyChannel(vo.getReplyChannel());
        row.setDestination(vo.getDestination());
        row.setTourId(vo.getTourId());
        row.setTravelWhen(vo.getTravelWhen());
        row.setAdults(vo.getAdults());
        row.setChildren(vo.getChildren());
        row.setAssigneeId(vo.getAssigneeId());
        row.setAssigneeName(vo.getAssigneeName());
        row.setLastContactTime(vo.getLastContactTime());
        row.setNextFollowUp(vo.getNextFollowUp());
        row.setOrderId(vo.getOrderId());
        row.setLostReason(vo.getLostReason());
        row.setReadStatus(vo.getReadStatus());
        return row;
    }

    private void enrichTourNames(List<EnquiryListVo> rows) {
        List<Long> tourIds = rows.stream().map(EnquiryListVo::getTourId).filter(java.util.Objects::nonNull).distinct().toList();
        if (tourIds.isEmpty()) {
            return;
        }
        Map<Long, String> names = tourMapper.selectList(Wrappers.lambdaQuery(HolidaysTour.class).in(HolidaysTour::getId, tourIds))
            .stream().collect(Collectors.toMap(HolidaysTour::getId, HolidaysTour::getName, (a, b) -> a));
        rows.forEach(row -> row.setTourName(names.get(row.getTourId())));
    }

    private void enrichOrderNos(List<EnquiryListVo> rows) {
        List<Long> orderIds = rows.stream().map(EnquiryListVo::getOrderId).filter(java.util.Objects::nonNull).distinct().toList();
        if (orderIds.isEmpty()) {
            return;
        }
        Map<Long, String> orderNos = orderMapper.selectList(Wrappers.lambdaQuery(HolidaysOrder.class).in(HolidaysOrder::getId, orderIds))
            .stream().collect(Collectors.toMap(HolidaysOrder::getId, HolidaysOrder::getOrderNo, (a, b) -> a));
        rows.forEach(row -> row.setOrderNo(orderNos.get(row.getOrderId())));
    }

    private EnquiryBo copyWithoutStatusFilter(EnquiryBo bo) {
        EnquiryBo copy = new EnquiryBo();
        if (bo != null) {
            copy.setEnquiryCategory(bo.getEnquiryCategory());
            copy.setAssigneeId(bo.getAssigneeId());
            copy.setCustomerUserId(bo.getCustomerUserId());
            copy.setKeyword(bo.getKeyword());
            copy.setCreateTimeFrom(bo.getCreateTimeFrom());
            copy.setCreateTimeTo(bo.getCreateTimeTo());
        }
        return copy;
    }

    private LambdaQueryWrapper<CustomerContactUs> buildQueryWrapper(EnquiryBo bo) {
        return buildEntityWrapper(bo);
    }

    private LambdaQueryWrapper<CustomerContactUs> buildEntityWrapper(EnquiryBo bo) {
        EnquiryBo query = bo == null ? new EnquiryBo() : bo;
        LambdaQueryWrapper<CustomerContactUs> wrapper = Wrappers.lambdaQuery(CustomerContactUs.class)
            .eq(CustomerContactUs::getDeleted, NOT_DELETED)
            .eq(StringUtils.isNotBlank(query.getEnquiryCategory()), CustomerContactUs::getEnquiryCategory, query.getEnquiryCategory())
            .in(query.getPipelineStatus() != null && !query.getPipelineStatus().isEmpty(),
                CustomerContactUs::getPipelineStatus, query.getPipelineStatus())
            .eq(query.getCustomerUserId() != null, CustomerContactUs::getCustomerUserId, query.getCustomerUserId())
            .ge(query.getCreateTimeFrom() != null, CustomerContactUs::getCreateTime,
                query.getCreateTimeFrom() == null ? null : query.getCreateTimeFrom().atStartOfDay())
            .le(query.getCreateTimeTo() != null, CustomerContactUs::getCreateTime,
                query.getCreateTimeTo() == null ? null : query.getCreateTimeTo().atTime(23, 59, 59))
            .le(query.getNextFollowUpBefore() != null, CustomerContactUs::getNextFollowUp, query.getNextFollowUpBefore())
            .orderByDesc(CustomerContactUs::getCreateTime)
            .orderByDesc(CustomerContactUs::getId);
        if (StringUtils.isNotBlank(query.getAssigneeId())) {
            Long assigneeId = "me".equalsIgnoreCase(query.getAssigneeId()) ? LoginHelper.getUserId() : Long.valueOf(query.getAssigneeId());
            wrapper.eq(CustomerContactUs::getAssigneeId, assigneeId);
        }
        if (Boolean.TRUE.equals(query.getOverdueFollowUp())) {
            wrapper.isNotNull(CustomerContactUs::getNextFollowUp)
                .lt(CustomerContactUs::getNextFollowUp, LocalDate.now())
                .notIn(CustomerContactUs::getPipelineStatus, List.of(EnquiryPipelineStatus.WON.name(), EnquiryPipelineStatus.LOST.name()));
        }
        if (StringUtils.isNotBlank(query.getKeyword())) {
            String keyword = query.getKeyword();
            wrapper.and(w -> w.like(CustomerContactUs::getFullName, keyword)
                .or().like(CustomerContactUs::getEmailAddress, keyword)
                .or().like(CustomerContactUs::getPhoneNumber, keyword)
                .or().like(CustomerContactUs::getMessage, keyword));
        }
        return wrapper;
    }

}
