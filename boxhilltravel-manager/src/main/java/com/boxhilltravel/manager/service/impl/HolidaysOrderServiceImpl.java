package com.boxhilltravel.manager.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderExtra;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.domain.HolidaysOrderTraveler;
import com.boxhilltravel.core.domain.bo.CancellationQuoteBo;
import com.boxhilltravel.core.domain.bo.HolidaysOrderBo;
import com.boxhilltravel.core.domain.vo.CancellationQuoteVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderExtraVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderPaymentVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderRefundVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderTravelerVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.boxhilltravel.core.util.CancellationChargeCalculator;
import com.boxhilltravel.manager.domain.excel.HolidaysOrderExportVo;
import com.boxhilltravel.core.mapper.HolidaysOrderExtraMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderRefundMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderTravelerMapper;
import com.boxhilltravel.manager.service.IHolidaysOrderService;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Order manager service implementation.
 */
@RequiredArgsConstructor
@Service
public class HolidaysOrderServiceImpl implements IHolidaysOrderService {

    private static final Integer ORDER_STATUS_PAID = 1;
    private static final Integer ORDER_STATUS_CONFIRMED = 2;
    private static final Integer ORDER_STATUS_COMPLETED = 3;
    private static final Integer ORDER_STATUS_CANCELLED = 4;
    private static final Integer ORDER_STATUS_REFUNDED = 5;

    /** Hard cap on exported rows: defense-in-depth against an unbounded CSV/Excel pull. */
    private static final int MAX_EXPORT_ROWS = 20000;

    private final HolidaysOrderMapper orderMapper;
    private final HolidaysOrderTravelerMapper travelerMapper;
    private final HolidaysOrderExtraMapper extraMapper;
    private final HolidaysOrderPaymentMapper paymentMapper;
    private final HolidaysOrderRefundMapper refundMapper;

    @Override
    public PageResult<HolidaysOrderVo> queryPageList(HolidaysOrderBo bo, PageQuery pageQuery) {
        Page<HolidaysOrderVo> page = orderMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public HolidaysOrderVo queryById(Long id) {
        HolidaysOrderVo vo = orderMapper.selectVoById(id);
        if (vo == null) {
            throw new ServiceException("Order not found");
        }
        fillChildren(vo);
        return vo;
    }

    @Override
    public Boolean markCompleted(Long id) {
        return markCompleted(id, false);
    }

    @Override
    public Boolean markCompleted(Long id, boolean force) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        Integer status = order.getStatus();
        if (ORDER_STATUS_COMPLETED.equals(status)) {
            throw new ServiceException("Order is already completed");
        }
        if (ORDER_STATUS_CANCELLED.equals(status) || ORDER_STATUS_REFUNDED.equals(status)) {
            throw new ServiceException("Cancelled or refunded orders cannot be marked as completed");
        }
        if (!ORDER_STATUS_PAID.equals(status) && !ORDER_STATUS_CONFIRMED.equals(status)) {
            throw new ServiceException("Only paid or confirmed orders can be marked as completed");
        }
        // The trip normally completes itself once the traveller is back (#152 B5); marking it
        // complete before the return date needs an explicit override.
        if (!force && order.getReturnDate() != null && !order.getReturnDate().isBefore(java.time.LocalDate.now())) {
            throw new ServiceException("This order's return date has not passed yet. Use force to override.");
        }
        int updated = orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id)
            .eq(HolidaysOrder::getStatus, status)
            .set(HolidaysOrder::getStatus, ORDER_STATUS_COMPLETED));
        if (updated == 0) {
            throw new ServiceException("Order status has changed");
        }
        return true;
    }

    @Override
    public int autoCompleteEligibleOrders(int daysAfterReturn) {
        java.time.LocalDate cutoff = java.time.LocalDate.now().minusDays(daysAfterReturn);
        List<HolidaysOrder> eligible = orderMapper.selectList(Wrappers.lambdaQuery(HolidaysOrder.class)
            .in(HolidaysOrder::getStatus, ORDER_STATUS_PAID, ORDER_STATUS_CONFIRMED)
            .isNotNull(HolidaysOrder::getReturnDate)
            .lt(HolidaysOrder::getReturnDate, cutoff)
            .last("limit 500"));
        int completed = 0;
        for (HolidaysOrder order : eligible) {
            int updated = orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
                .eq(HolidaysOrder::getId, order.getId())
                .eq(HolidaysOrder::getStatus, order.getStatus())
                .set(HolidaysOrder::getStatus, ORDER_STATUS_COMPLETED));
            completed += updated;
        }
        return completed;
    }

    @Override
    public List<HolidaysOrderExportVo> queryExportList(HolidaysOrderBo bo) {
        LambdaQueryWrapper<HolidaysOrder> wrapper = buildQueryWrapper(bo).last("limit " + MAX_EXPORT_ROWS);
        List<HolidaysOrderVo> rows = orderMapper.selectVoList(wrapper);
        return rows.stream().map(this::toExportVo).toList();
    }

    @Override
    public CancellationQuoteVo quoteCancellation(Long id, CancellationQuoteBo bo) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        if (order.getDepartureDate() == null) {
            throw new ServiceException("Order has no departure date");
        }
        int cancellingCount = bo.getCancellingTravelerCount();
        int travelerCount = order.getTravelerCount() == null || order.getTravelerCount() <= 0 ? 1 : order.getTravelerCount();
        if (cancellingCount > travelerCount) {
            throw new ServiceException("Cancelling traveller count exceeds the order's traveller count");
        }
        LocalDate requestReceivedDate = bo.getRequestReceivedDate() != null ? bo.getRequestReceivedDate()
            : LocalDate.now(CancellationChargeCalculator.REQUEST_TIME_ZONE);
        long daysBeforeDeparture = CancellationChargeCalculator.daysBeforeDeparture(order.getDepartureDate(), requestReceivedDate);

        // Equal split across travellers: the order does not yet store a per-traveller price
        // (single-room supplement, #68), so this is an approximation until that data exists.
        BigDecimal orderTourAmount = order.getTourAmount() == null ? BigDecimal.ZERO : order.getTourAmount();
        BigDecimal orderPaidAmount = order.getPaidAmount() == null ? BigDecimal.ZERO : order.getPaidAmount();
        BigDecimal perTravelerShare = BigDecimal.valueOf(cancellingCount)
            .divide(BigDecimal.valueOf(travelerCount), 10, RoundingMode.HALF_UP);
        BigDecimal chargeBase = orderTourAmount.multiply(perTravelerShare).setScale(2, RoundingMode.HALF_UP);
        BigDecimal amountConsidered = orderPaidAmount.multiply(perTravelerShare).setScale(2, RoundingMode.HALF_UP);

        List<CancellationChargeCalculator.NonRefundableItem> nonRefundableItems = bo.getNonRefundableItems() == null
            ? List.of()
            : bo.getNonRefundableItems().stream()
                .map(item -> new CancellationChargeCalculator.NonRefundableItem(item.getLabel(), item.getAmount()))
                .toList();

        CancellationChargeCalculator.Result result = CancellationChargeCalculator.calculate(
            chargeBase, amountConsidered, nonRefundableItems, daysBeforeDeparture, order.getPolicyCode());

        CancellationQuoteVo vo = new CancellationQuoteVo();
        vo.setCancellingTravelerCount(cancellingCount);
        vo.setRequestReceivedDate(requestReceivedDate);
        vo.setDepartureDate(order.getDepartureDate());
        vo.setDaysBeforeDeparture(result.daysBeforeDeparture());
        vo.setBandPercent(result.bandPercent());
        vo.setAppliedPolicyCode(result.appliedPolicyCode());
        vo.setBandCharge(result.bandCharge());
        vo.setNonRefundableTotal(result.nonRefundableTotal());
        vo.setTotalChargeBeforeCap(result.totalChargeBeforeCap());
        vo.setTotalCharge(result.totalCharge());
        vo.setCapApplied(result.capApplied());
        vo.setChargeBase(chargeBase);
        vo.setAmountConsidered(amountConsidered);
        vo.setSuggestedRefund(result.suggestedRefund());
        return vo;
    }

    private HolidaysOrderExportVo toExportVo(HolidaysOrderVo vo) {
        HolidaysOrderExportVo export = new HolidaysOrderExportVo();
        export.setOrderNo(vo.getOrderNo());
        export.setTourName(vo.getTourName());
        export.setDepartureDate(vo.getDepartureDate());
        export.setReturnDate(vo.getReturnDate());
        export.setCustomerEmail(vo.getCustomerEmail());
        export.setCustomerUsername(vo.getCustomerUsername());
        export.setContactName(vo.getContactName());
        export.setContactPhone(vo.getContactPhone());
        export.setTravelerCount(vo.getTravelerCount());
        export.setCurrency(vo.getCurrency());
        export.setTotalAmount(vo.getTotalAmount());
        export.setPaidAmount(vo.getPaidAmount());
        export.setRefundedAmount(vo.getRefundedAmount());
        export.setStatusLabel(orderStatusLabel(vo.getStatus()));
        export.setCreateTime(vo.getCreateTime());
        return export;
    }

    private String orderStatusLabel(Integer status) {
        if (status == null) {
            return "-";
        }
        return switch (status) {
            case 0 -> "Pending payment";
            case 1 -> "Paid";
            case 2 -> "Confirmed";
            case 3 -> "Completed";
            case 4 -> "Cancelled";
            case 5 -> "Refunded";
            default -> String.valueOf(status);
        };
    }

    private LambdaQueryWrapper<HolidaysOrder> buildQueryWrapper(HolidaysOrderBo bo) {
        HolidaysOrderBo query = bo == null ? new HolidaysOrderBo() : bo;
        LambdaQueryWrapper<HolidaysOrder> wrapper = Wrappers.lambdaQuery(HolidaysOrder.class)
            .like(StringUtils.isNotBlank(query.getOrderNo()), HolidaysOrder::getOrderNo, query.getOrderNo())
            .like(StringUtils.isNotBlank(query.getTourName()), HolidaysOrder::getTourName, query.getTourName())
            .eq(query.getStatus() != null, HolidaysOrder::getStatus, query.getStatus())
            // #152 B13: only applies when no specific status was asked for, so filtering by
            // "Cancelled" explicitly still works.
            .ne(query.getStatus() == null && Boolean.TRUE.equals(query.getExcludeAbandoned()),
                HolidaysOrder::getStatus, ORDER_STATUS_CANCELLED);
        if (StringUtils.isNotBlank(query.getCustomerKeyword())) {
            wrapper.and(w -> w.like(HolidaysOrder::getCustomerUsername, query.getCustomerKeyword())
                .or()
                .like(HolidaysOrder::getCustomerEmail, query.getCustomerKeyword())
                .or()
                .like(HolidaysOrder::getContactName, query.getCustomerKeyword())
                .or()
                .like(HolidaysOrder::getContactEmail, query.getCustomerKeyword())
                .or()
                .like(HolidaysOrder::getContactPhone, query.getCustomerKeyword()));
        }
        Map<String, Object> params = query.getParams();
        if (params != null) {
            Object beginCreateTime = params.get("beginCreateTime");
            Object endCreateTime = params.get("endCreateTime");
            if (beginCreateTime != null && StringUtils.isNotBlank(beginCreateTime.toString())) {
                wrapper.ge(HolidaysOrder::getCreateTime, beginCreateTime);
            }
            if (endCreateTime != null && StringUtils.isNotBlank(endCreateTime.toString())) {
                wrapper.le(HolidaysOrder::getCreateTime, endCreateTime);
            }
        }
        return wrapper.orderByDesc(HolidaysOrder::getCreateTime).orderByDesc(HolidaysOrder::getId);
    }

    private void fillChildren(HolidaysOrderVo vo) {
        List<HolidaysOrderTravelerVo> travelers = travelerMapper.selectVoList(Wrappers.lambdaQuery(HolidaysOrderTraveler.class)
            .eq(HolidaysOrderTraveler::getOrderId, vo.getId())
            .orderByAsc(HolidaysOrderTraveler::getTravelerNo)
            .orderByAsc(HolidaysOrderTraveler::getId));
        List<HolidaysOrderExtraVo> extras = extraMapper.selectVoList(Wrappers.lambdaQuery(HolidaysOrderExtra.class)
            .eq(HolidaysOrderExtra::getOrderId, vo.getId())
            .orderByAsc(HolidaysOrderExtra::getId));
        HolidaysOrderPaymentVo payment = paymentMapper.selectVoOne(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
            .eq(HolidaysOrderPayment::getOrderId, vo.getId())
            .orderByAsc(HolidaysOrderPayment::getId)
            .last("limit 1"));
        vo.setTravelers(travelers);
        vo.setExtras(extras);
        vo.setPayment(payment);
        List<HolidaysOrderRefundVo> refunds = refundMapper.selectVoList(Wrappers.lambdaQuery(com.boxhilltravel.core.domain.HolidaysOrderRefund.class)
            .eq(com.boxhilltravel.core.domain.HolidaysOrderRefund::getOrderId, vo.getId())
            .orderByDesc(com.boxhilltravel.core.domain.HolidaysOrderRefund::getId));
        vo.setRefunds(refunds);
    }

}
