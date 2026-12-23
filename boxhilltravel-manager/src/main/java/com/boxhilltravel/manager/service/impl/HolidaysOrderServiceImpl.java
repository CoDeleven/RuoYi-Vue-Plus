package com.boxhilltravel.manager.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.constant.OrderStatus;
import com.boxhilltravel.core.constant.OrderType;
import com.boxhilltravel.core.constant.PaymentType;
import com.boxhilltravel.core.constant.TravelerDetailsStatus;
import com.boxhilltravel.core.util.RoomPricing;
import com.boxhilltravel.core.util.TravelerDetailsChecker;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderExtra;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.domain.HolidaysOrderTraveler;
import com.boxhilltravel.core.domain.HolidaysTour;
import com.boxhilltravel.core.domain.bo.CancellationQuoteBo;
import com.boxhilltravel.core.domain.bo.HolidaysOrderBo;
import com.boxhilltravel.core.domain.vo.CancellationQuoteVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderEventVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderExtraVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderPaymentVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderRefundVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderTravelerVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderEventMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.core.util.CancellationChargeCalculator;
import com.boxhilltravel.manager.domain.bo.AddTravelerBo;
import com.boxhilltravel.manager.domain.bo.AdjustDatesBo;
import com.boxhilltravel.manager.domain.bo.ChangeDepartureBo;
import com.boxhilltravel.manager.domain.bo.OrderCancelBo;
import com.boxhilltravel.manager.domain.bo.RemoveTravelerBo;
import com.boxhilltravel.manager.domain.bo.RoomArrangementBo;
import com.boxhilltravel.manager.domain.bo.StaffTravelerEditBo;
import com.boxhilltravel.manager.domain.excel.HolidaysOrderExportVo;
import com.boxhilltravel.core.mapper.HolidaysOrderExtraMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderRefundMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderTravelerMapper;
import com.boxhilltravel.manager.service.IHolidaysOrderService;
import com.boxhilltravel.payment.constant.PaymentStatus;
import com.boxhilltravel.payment.service.StripePaymentService;
import com.boxhilltravel.payment.service.StripeRefundService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.satoken.utils.LoginHelper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Order manager service implementation.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class HolidaysOrderServiceImpl implements IHolidaysOrderService {

    private static final Integer ORDER_STATUS_PAID = OrderStatus.PAID.getCode();
    private static final Integer ORDER_STATUS_CONFIRMED = OrderStatus.CONFIRMED.getCode();
    private static final Integer ORDER_STATUS_COMPLETED = OrderStatus.COMPLETED.getCode();
    private static final Integer ORDER_STATUS_CANCELLED = OrderStatus.CANCELLED.getCode();
    private static final Integer ORDER_STATUS_REFUNDED = OrderStatus.REFUNDED.getCode();

    /** {@link HolidaysOrderBo#getBalanceFilter()} values (#136). */
    private static final String BALANCE_FILTER_DUE_SOON = "DUE_SOON";
    private static final String BALANCE_FILTER_OVERDUE = "OVERDUE";

    /** How many days ahead counts as "due soon" in the admin balance filter; shares the same
     * setting as the first balance-reminder email so staff see the same orders the customer is
     * about to be/was just reminded about (#136). */
    @Value("${holidays.deposit.first-reminder-days:14}")
    private int balanceDueSoonWindowDays;

    /** Hard cap on exported rows: defense-in-depth against an unbounded CSV/Excel pull. */
    private static final int MAX_EXPORT_ROWS = 20000;

    /** Full passport numbers are only ever returned to a holder of this permission; everyone
     * else sees a masked value (#134). */
    private static final String PII_PERMISSION = "boxhilltravel_manager:order:pii";

    private final HolidaysOrderMapper orderMapper;
    private final HolidaysOrderTravelerMapper travelerMapper;
    private final HolidaysOrderExtraMapper extraMapper;
    private final HolidaysOrderPaymentMapper paymentMapper;
    private final HolidaysOrderRefundMapper refundMapper;
    private final HolidaysOrderEventMapper eventMapper;
    private final HolidaysDepartureMapper departureMapper;
    private final HolidaysTourMapper tourMapper;
    private final OrderEventRecorder eventRecorder;
    private final StripePaymentService stripePaymentService;
    private final StripeRefundService stripeRefundService;
    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;
    private final com.boxhilltravel.core.service.TeamNotificationService teamNotificationService;

    @Override
    public PageResult<HolidaysOrderVo> queryPageList(HolidaysOrderBo bo, PageQuery pageQuery) {
        Page<HolidaysOrderVo> page = orderMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        try {
            fillPassportCompleteness(page.getRecords());
        } catch (Exception e) {
            // The order list itself must still load even if this best-effort enrichment fails;
            // staff can still see and action every order without the passport-complete flag.
            log.error("Failed to compute passport completeness for the order list; continuing without it", e);
        }
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    @Override
    public HolidaysOrderVo queryById(Long id) {
        HolidaysOrderVo vo = orderMapper.selectVoById(id);
        if (vo == null) {
            throw new ServiceException("Order not found");
        }
        fillChildren(vo);
        maskPassportsIfNeeded(vo);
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
        nonRefundableItems = withTailorMadeNonRefundable(order, nonRefundableItems, perTravelerShare);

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

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean confirm(Long id) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        if (!ORDER_STATUS_PAID.equals(order.getStatus())) {
            throw new ServiceException("Only paid orders can be confirmed");
        }
        int updated = orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id)
            .eq(HolidaysOrder::getStatus, ORDER_STATUS_PAID)
            .set(HolidaysOrder::getStatus, ORDER_STATUS_CONFIRMED));
        if (updated == 0) {
            throw new ServiceException("Order status has changed");
        }
        eventRecorder.recordStatusChange(id, ORDER_STATUS_PAID, ORDER_STATUS_CONFIRMED, "Confirmed by staff", LoginHelper.getUserId());
        sendConfirmationEmail(order);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean resendConfirmation(Long id) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        if (!ORDER_STATUS_CONFIRMED.equals(order.getStatus()) && !ORDER_STATUS_COMPLETED.equals(order.getStatus())) {
            throw new ServiceException("Only a confirmed order has a confirmation to resend");
        }
        sendConfirmationEmail(order);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean cancel(Long id, OrderCancelBo bo) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        Integer status = order.getStatus();
        if (ORDER_STATUS_CANCELLED.equals(status) || ORDER_STATUS_REFUNDED.equals(status) || ORDER_STATUS_COMPLETED.equals(status)) {
            throw new ServiceException("This order cannot be cancelled");
        }
        int updated = orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id)
            .eq(HolidaysOrder::getStatus, status)
            .set(HolidaysOrder::getStatus, ORDER_STATUS_CANCELLED));
        if (updated == 0) {
            throw new ServiceException("Order status has changed");
        }
        // A pending order's payment session was never completed; a paid/confirmed order's
        // payment record correctly stays PAID even though the order itself is now cancelled -
        // the refund given, if any, is tracked separately below.
        if (OrderStatus.PENDING_PAYMENT.is(status)) {
            paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
                .set(HolidaysOrderPayment::getStatus, PaymentStatus.EXPIRED)
                .eq(HolidaysOrderPayment::getOrderId, id)
                .in(HolidaysOrderPayment::getStatus, PaymentStatus.PENDING, PaymentStatus.CHECKOUT_CREATED, PaymentStatus.PROCESSING));
        }
        // Every pre-cancel status here (pending, paid, confirmed) still holds this order's seat
        // reservation; cancelled/refunded/completed orders were already rejected above.
        stripePaymentService.releaseSeats(order);
        eventRecorder.recordStatusChange(id, status, ORDER_STATUS_CANCELLED, bo.getReason(), LoginHelper.getUserId());
        if (bo.getRefundAmount() != null && bo.getRefundAmount().signum() > 0) {
            stripeRefundService.createRefund(id, bo.getRefundAmount(), bo.getReason());
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean unlockTravelerDetails(Long id) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        List<HolidaysOrderTraveler> travelers = travelerMapper.selectList(Wrappers.lambdaQuery(HolidaysOrderTraveler.class)
            .eq(HolidaysOrderTraveler::getOrderId, id));
        String newStatus = TravelerDetailsChecker.allComplete(travelers)
            ? TravelerDetailsStatus.PENDING_CONFIRMATION
            : TravelerDetailsStatus.INCOMPLETE;
        orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id)
            .set(HolidaysOrder::getTravelerStatus, newStatus)
            .set(HolidaysOrder::getTravelerConfirmedAt, null)
            .set(HolidaysOrder::getTravelerConfirmedBy, null));
        eventRecorder.record(id, null, null, "TRAVELER_DETAILS_UNLOCKED", "Unlocked by staff", LoginHelper.getUserId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean lockTravelerDetails(Long id) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id)
            .set(HolidaysOrder::getTravelerStatus, TravelerDetailsStatus.CONFIRMED)
            .set(HolidaysOrder::getTravelerConfirmedAt, LocalDateTime.now())
            .set(HolidaysOrder::getTravelerConfirmedBy, null));
        eventRecorder.record(id, null, null, "TRAVELER_DETAILS_LOCKED", "Locked by staff", LoginHelper.getUserId());
        return true;
    }

    /** Statuses whose traveller details can still be self-edited or need chasing up: pending,
     * deposit paid, paid, confirmed. Cancelled/refunded/completed orders are left alone (#79). */
    private static final List<Integer> TRAVELER_LOCK_ELIGIBLE_STATUSES =
        List.of(OrderStatus.PENDING_PAYMENT.getCode(), OrderStatus.DEPOSIT_PAID.getCode(),
            OrderStatus.PAID.getCode(), OrderStatus.CONFIRMED.getCode());

    @Override
    public int sendTravelerLockReminders(int firstReminderDays, int secondReminderDays) {
        LocalDate today = LocalDate.now();
        List<HolidaysOrder> dueFirst = orderMapper.selectList(Wrappers.lambdaQuery(HolidaysOrder.class)
            .in(HolidaysOrder::getStatus, TRAVELER_LOCK_ELIGIBLE_STATUSES)
            .ne(HolidaysOrder::getTravelerStatus, TravelerDetailsStatus.CONFIRMED)
            .isNull(HolidaysOrder::getTravelerReminder14SentAt)
            .isNotNull(HolidaysOrder::getTravelerLockDeadline)
            .le(HolidaysOrder::getTravelerLockDeadline, today.plusDays(firstReminderDays))
            .last("limit 500"));
        int sent = 0;
        for (HolidaysOrder order : dueFirst) {
            if (sendTravelerLockReminderEmail(order)) {
                orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
                    .eq(HolidaysOrder::getId, order.getId())
                    .set(HolidaysOrder::getTravelerReminder14SentAt, LocalDateTime.now()));
                sent++;
            }
        }
        List<HolidaysOrder> dueSecond = orderMapper.selectList(Wrappers.lambdaQuery(HolidaysOrder.class)
            .in(HolidaysOrder::getStatus, TRAVELER_LOCK_ELIGIBLE_STATUSES)
            .ne(HolidaysOrder::getTravelerStatus, TravelerDetailsStatus.CONFIRMED)
            .isNull(HolidaysOrder::getTravelerReminder7SentAt)
            .isNotNull(HolidaysOrder::getTravelerLockDeadline)
            .le(HolidaysOrder::getTravelerLockDeadline, today.plusDays(secondReminderDays))
            .last("limit 500"));
        for (HolidaysOrder order : dueSecond) {
            if (sendTravelerLockReminderEmail(order)) {
                orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
                    .eq(HolidaysOrder::getId, order.getId())
                    .set(HolidaysOrder::getTravelerReminder7SentAt, LocalDateTime.now()));
                sent++;
            }
        }
        return sent;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int autoLockOverdueTravelerDetails() {
        List<HolidaysOrder> overdue = orderMapper.selectList(Wrappers.lambdaQuery(HolidaysOrder.class)
            .in(HolidaysOrder::getStatus, TRAVELER_LOCK_ELIGIBLE_STATUSES)
            .ne(HolidaysOrder::getTravelerStatus, TravelerDetailsStatus.CONFIRMED)
            .isNotNull(HolidaysOrder::getTravelerLockDeadline)
            .lt(HolidaysOrder::getTravelerLockDeadline, LocalDate.now())
            .last("limit 500"));
        int locked = 0;
        for (HolidaysOrder order : overdue) {
            int updated = orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
                .eq(HolidaysOrder::getId, order.getId())
                .ne(HolidaysOrder::getTravelerStatus, TravelerDetailsStatus.CONFIRMED)
                .set(HolidaysOrder::getTravelerStatus, TravelerDetailsStatus.CONFIRMED)
                .set(HolidaysOrder::getTravelerConfirmedAt, LocalDateTime.now()));
            if (updated == 0) {
                continue;
            }
            locked++;
            eventRecorder.record(order.getId(), null, null, "TRAVELER_DETAILS_AUTO_LOCKED",
                "Deadline passed without the customer confirming; auto-locked and the team notified", null);
            notifyTeamOfAutoLockedOrder(order);
        }
        return locked;
    }

    private boolean sendTravelerLockReminderEmail(HolidaysOrder order) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || StringUtils.isBlank(order.getContactEmail())) {
            return false;
        }
        try {
            String link = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/") + "account/orders/" + order.getId();
            StringBuilder html = new StringBuilder();
            html.append("<p>Hi ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getContactName(), "there"))).append(",</p>");
            html.append("<p>Please check and confirm the traveller details for booking <strong>")
                .append(HtmlUtils.htmlEscape(order.getOrderNo())).append("</strong> by <strong>")
                .append(order.getTravelerLockDeadline()).append("</strong>. After that date we will need to lock them in as they are.</p>");
            html.append("<p><a href=\"").append(link).append("\">Review and confirm your booking</a></p>");
            html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
            MailBuilder.of()
                .to(order.getContactEmail())
                .subject("Please confirm your traveller details: " + order.getOrderNo())
                .html(html.toString())
                .send();
            return true;
        } catch (Exception ex) {
            log.warn("Failed to send traveller-lock reminder email, orderId={}", order.getId(), ex);
            return false;
        }
    }

    private void notifyTeamOfAutoLockedOrder(HolidaysOrder order) {
        String subject = "Traveller details auto-locked: " + order.getOrderNo();
        String html = "<p>Order <strong>" + HtmlUtils.htmlEscape(order.getOrderNo())
            + "</strong> reached its traveller-details deadline without the customer confirming. "
            + "It has been auto-locked; please check it for missing details.</p>"
            + "<p><a href=\"" + teamNotificationService.adminUrl("boxhilltravel_manager/order") + "\">View in admin</a></p>";
        teamNotificationService.notifyTeam(subject, html, order.getContactEmail());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean resendBalanceLink(Long id) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        if (!OrderStatus.DEPOSIT_PAID.is(order.getStatus())) {
            throw new ServiceException("This order has no balance payment to send");
        }
        if (!sendBalanceEmail(order, "Your balance payment: " + order.getOrderNo())) {
            throw new ServiceException("Unable to send the balance email");
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public com.boxhilltravel.payment.domain.vo.PaymentCheckoutVo createPaymentLink(Long id, boolean sendEmail) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        if (order.getCustomerUserId() == null) {
            throw new ServiceException("This order has no customer account to pay with");
        }
        com.boxhilltravel.payment.domain.vo.PaymentCheckoutVo checkout =
            stripePaymentService.createCheckoutSession(id, order.getCustomerUserId());
        if (sendEmail && !sendPaymentLinkEmail(order, checkout)) {
            throw new ServiceException("Payment link created, but the email could not be sent");
        }
        return checkout;
    }

    /** Emails the website order page, not the raw Stripe URL, so the link still works after the
     * Checkout Session's own 24h expiry (#142 1.6) - the page calls /pay again for a fresh one. */
    private boolean sendPaymentLinkEmail(HolidaysOrder order, com.boxhilltravel.payment.domain.vo.PaymentCheckoutVo checkout) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || StringUtils.isBlank(order.getContactEmail())) {
            return false;
        }
        try {
            String link = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/") + "account/orders/" + order.getId();
            StringBuilder html = new StringBuilder();
            html.append("<p>Hi ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getContactName(), "there"))).append(",</p>");
            html.append("<p>Here is your payment link for booking <strong>").append(HtmlUtils.htmlEscape(order.getOrderNo()))
                .append("</strong>: <strong>").append(checkout.getAmount()).append(' ').append(HtmlUtils.htmlEscape(checkout.getCurrency()))
                .append("</strong>");
            if (checkout.getExpiresAt() != null) {
                html.append(", due by <strong>").append(checkout.getExpiresAt()).append("</strong>");
            }
            html.append(".</p>");
            html.append("<p><a href=\"").append(link).append("\">View and pay</a></p>");
            html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
            MailBuilder.of()
                .to(order.getContactEmail())
                .subject("Your payment link: " + order.getOrderNo())
                .html(html.toString())
                .send();
            return true;
        } catch (Exception ex) {
            log.warn("Failed to send the payment-link email, orderId={}", order.getId(), ex);
            return false;
        }
    }

    private static final List<Integer> BALANCE_DUE_ELIGIBLE_STATUSES = List.of(OrderStatus.DEPOSIT_PAID.getCode());

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int sendBalanceReminders(int firstReminderDays, int secondReminderDays) {
        LocalDate today = LocalDate.now();
        int sent = 0;
        sent += sendBalanceRemindersDue(today.plusDays(firstReminderDays), HolidaysOrder::getBalanceReminder14SentAt,
            HolidaysOrder::setBalanceReminder14SentAt);
        sent += sendBalanceRemindersDue(today.plusDays(secondReminderDays), HolidaysOrder::getBalanceReminder3SentAt,
            HolidaysOrder::setBalanceReminder3SentAt);
        sent += sendBalanceRemindersDue(today, HolidaysOrder::getBalanceReminderDueSentAt,
            HolidaysOrder::setBalanceReminderDueSentAt);
        return sent;
    }

    private int sendBalanceRemindersDue(LocalDate notLaterThan, java.util.function.Function<HolidaysOrder, LocalDateTime> sentAtGetter,
                                         java.util.function.BiConsumer<HolidaysOrder, LocalDateTime> sentAtSetter) {
        List<HolidaysOrder> due = orderMapper.selectList(Wrappers.lambdaQuery(HolidaysOrder.class)
            .in(HolidaysOrder::getStatus, BALANCE_DUE_ELIGIBLE_STATUSES)
            .isNotNull(HolidaysOrder::getBalanceDueDate)
            .le(HolidaysOrder::getBalanceDueDate, notLaterThan)
            .last("limit 500"));
        int sent = 0;
        for (HolidaysOrder order : due) {
            if (sentAtGetter.apply(order) != null) {
                continue;
            }
            if (sendBalanceEmail(order, "Your balance is due: " + order.getOrderNo())) {
                LocalDateTime now = LocalDateTime.now();
                HolidaysOrder update = new HolidaysOrder();
                update.setId(order.getId());
                sentAtSetter.accept(update, now);
                orderMapper.updateById(update);
                sent++;
            }
        }
        return sent;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int flagOverdueBalances() {
        List<HolidaysOrder> overdue = orderMapper.selectList(Wrappers.lambdaQuery(HolidaysOrder.class)
            .in(HolidaysOrder::getStatus, BALANCE_DUE_ELIGIBLE_STATUSES)
            .isNotNull(HolidaysOrder::getBalanceDueDate)
            .lt(HolidaysOrder::getBalanceDueDate, LocalDate.now())
            .isNull(HolidaysOrder::getBalanceOverdueNotifiedAt)
            .last("limit 500"));
        int flagged = 0;
        for (HolidaysOrder order : overdue) {
            int updated = orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
                .eq(HolidaysOrder::getId, order.getId())
                .isNull(HolidaysOrder::getBalanceOverdueNotifiedAt)
                .set(HolidaysOrder::getBalanceOverdueNotifiedAt, LocalDateTime.now()));
            if (updated == 0) {
                continue;
            }
            flagged++;
            eventRecorder.record(order.getId(), null, null, "BALANCE_OVERDUE",
                "Balance payment passed its due date unpaid; staff notified. The order was not cancelled automatically.", null);
            notifyTeamOfOverdueBalance(order);
        }
        return flagged;
    }

    private void notifyTeamOfOverdueBalance(HolidaysOrder order) {
        String subject = "Balance overdue: " + order.getOrderNo();
        String html = "<p>Order <strong>" + HtmlUtils.htmlEscape(order.getOrderNo())
            + "</strong>'s balance of " + order.getBalanceAmount() + " " + HtmlUtils.htmlEscape(order.getCurrency())
            + " was due on " + order.getBalanceDueDate() + " and has not been paid. The booking has <strong>not</strong>"
            + " been cancelled automatically; please follow up per the cancellation terms.</p>"
            + "<p><a href=\"" + teamNotificationService.adminUrl("boxhilltravel_manager/order") + "\">View in admin</a></p>";
        teamNotificationService.notifyTeam(subject, html, order.getContactEmail());
    }

    private boolean sendBalanceEmail(HolidaysOrder order, String subject) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || StringUtils.isBlank(order.getContactEmail())) {
            return false;
        }
        try {
            String link = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/") + "account/orders/" + order.getId();
            StringBuilder html = new StringBuilder();
            html.append("<p>Hi ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getContactName(), "there"))).append(",</p>");
            html.append("<p>The balance for booking <strong>").append(HtmlUtils.htmlEscape(order.getOrderNo()))
                .append("</strong> is <strong>").append(order.getBalanceAmount()).append(' ').append(HtmlUtils.htmlEscape(order.getCurrency()))
                .append("</strong>, due by <strong>").append(order.getBalanceDueDate()).append("</strong>.</p>");
            html.append("<p>No automatic charge will be made - please pay it yourself from My bookings.</p>");
            html.append("<p><a href=\"").append(link).append("\">Pay your balance</a></p>");
            html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
            MailBuilder.of()
                .to(order.getContactEmail())
                .subject(subject)
                .html(html.toString())
                .send();
            return true;
        } catch (Exception ex) {
            log.warn("Failed to send balance-payment email, orderId={}", order.getId(), ex);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateTraveler(Long id, Long travelerId, StaffTravelerEditBo bo) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        HolidaysOrderTraveler traveler = travelerMapper.selectById(travelerId);
        if (traveler == null || !traveler.getOrderId().equals(id)) {
            throw new ServiceException("Traveller not found on this order");
        }
        traveler.setPrimaryTraveler(bo.getPrimaryTraveler());
        traveler.setTitle(bo.getTitle());
        traveler.setFirstName(bo.getFirstName());
        traveler.setMiddleName(bo.getMiddleName());
        traveler.setLastName(bo.getLastName());
        traveler.setNoMiddleName(bo.getNoMiddleName());
        traveler.setDateOfBirth(bo.getDateOfBirth());
        traveler.setEmail(bo.getEmail());
        traveler.setPhone(bo.getPhone());
        traveler.setPlaceOfBirth(bo.getPlaceOfBirth());
        traveler.setNationality(bo.getNationality());
        traveler.setPassportNumber(bo.getPassportNumber());
        traveler.setPassportExpiryDate(bo.getPassportExpiryDate());
        traveler.setAddress(bo.getAddress());
        traveler.setCity(bo.getCity());
        traveler.setRegion(bo.getRegion());
        traveler.setPostalCode(bo.getPostalCode());
        traveler.setCountry(bo.getCountry());
        travelerMapper.updateById(traveler);
        eventRecorder.record(id, null, null, "TRAVELER_EDITED",
            "Traveller #" + traveler.getTravelerNo() + " details updated by staff", LoginHelper.getUserId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean replaceTraveler(Long id, Long travelerId, StaffTravelerEditBo bo) {
        HolidaysOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        requireAmendable(order);
        HolidaysOrderTraveler traveler = travelerMapper.selectById(travelerId);
        if (traveler == null || !traveler.getOrderId().equals(id)) {
            throw new ServiceException("Traveller not found on this order");
        }
        String oldName = travelerFullName(traveler);
        traveler.setPrimaryTraveler(bo.getPrimaryTraveler());
        traveler.setTitle(bo.getTitle());
        traveler.setFirstName(bo.getFirstName());
        traveler.setMiddleName(bo.getMiddleName());
        traveler.setLastName(bo.getLastName());
        traveler.setNoMiddleName(bo.getNoMiddleName());
        traveler.setDateOfBirth(bo.getDateOfBirth());
        traveler.setEmail(bo.getEmail());
        traveler.setPhone(bo.getPhone());
        traveler.setPlaceOfBirth(bo.getPlaceOfBirth());
        traveler.setNationality(bo.getNationality());
        traveler.setPassportNumber(bo.getPassportNumber());
        traveler.setPassportExpiryDate(bo.getPassportExpiryDate());
        traveler.setAddress(bo.getAddress());
        traveler.setCity(bo.getCity());
        traveler.setRegion(bo.getRegion());
        traveler.setPostalCode(bo.getPostalCode());
        traveler.setCountry(bo.getCountry());
        travelerMapper.updateById(traveler);
        String newName = travelerFullName(traveler);
        // A replacement is free regardless of lock state (#79 only restricts customer self-edit),
        // and logged distinctly from an ordinary detail edit so staff can see it happened (#137).
        eventRecorder.record(id, null, null, "TRAVELER_REPLACED",
            "Traveller #" + traveler.getTravelerNo() + " replaced: " + oldName + " -> " + newName + " (free, staff only)",
            LoginHelper.getUserId());
        sendAmendmentNotice(order, "a traveller on your booking was replaced", null);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean changeDeparture(Long id, ChangeDepartureBo bo) {
        HolidaysOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        requireAmendable(order);
        if (bo.getNewDepartureId().equals(order.getDepartureId())) {
            throw new ServiceException("This order is already on that departure");
        }
        HolidaysDeparture newDeparture = departureMapper.selectById(bo.getNewDepartureId());
        if (newDeparture == null || !newDeparture.getTourId().equals(order.getTourId())) {
            throw new ServiceException("Departure not found for this tour");
        }
        if (!Integer.valueOf(1).equals(newDeparture.getStatus())) {
            throw new ServiceException("That departure is not open for booking");
        }
        int travelerCount = order.getTravelerCount() == null ? 1 : order.getTravelerCount();

        // Reserve on the new departure first: if there isn't room, nothing about the order changes.
        HolidaysOrder reserveStub = new HolidaysOrder();
        reserveStub.setDepartureId(bo.getNewDepartureId());
        reserveStub.setTravelerCount(travelerCount);
        if (!stripePaymentService.reserveSeatsIfAvailable(reserveStub)) {
            throw new ServiceException("Not enough seats available on that departure");
        }
        HolidaysOrder releaseStub = new HolidaysOrder();
        releaseStub.setDepartureId(order.getDepartureId());
        releaseStub.setTravelerCount(travelerCount);
        stripePaymentService.releaseSeats(releaseStub);

        BigDecimal unitPrice = newDeparture.getSalePrice() != null ? newDeparture.getSalePrice() : newDeparture.getBasePrice();
        HolidaysTour tour = tourMapper.selectById(order.getTourId());
        BigDecimal singleSupplement = tour == null ? order.getSingleSupplement() : tour.getSingleSupplement();
        int singleRooms = order.getSingleRooms() == null ? 0 : order.getSingleRooms();
        RoomPricing.Result pricing = RoomPricing.calculate(travelerCount, singleRooms,
            unitPrice == null ? BigDecimal.ZERO : unitPrice, singleSupplement);
        BigDecimal extrasAmount = order.getExtrasAmount() == null ? BigDecimal.ZERO : order.getExtrasAmount();
        BigDecimal oldTotal = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();
        BigDecimal newTotal = pricing.tourAmount().add(pricing.singleSupplementAmount()).add(extrasAmount);

        Long oldDepartureId = order.getDepartureId();
        LocalDate oldDepartureDate = order.getDepartureDate();
        order.setDepartureId(bo.getNewDepartureId());
        order.setDepartureDate(newDeparture.getDepartureDate());
        order.setReturnDate(newDeparture.getReturnDate());
        order.setUnitPrice(unitPrice);
        order.setTourAmount(pricing.tourAmount());
        order.setSingleSupplementAmount(pricing.singleSupplementAmount());
        applyPriceDifference(order, oldTotal, newTotal, "DEPARTURE_CHANGED",
            "Moved from departure #" + oldDepartureId + " (" + oldDepartureDate + ") to #" + bo.getNewDepartureId()
                + " (" + newDeparture.getDepartureDate() + ")");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean addTraveler(Long id, AddTravelerBo bo) {
        HolidaysOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        requireAmendable(order);
        int currentCount = order.getTravelerCount() == null ? 0 : order.getTravelerCount();
        int newCount = currentCount + 1;

        HolidaysOrder reserveStub = new HolidaysOrder();
        reserveStub.setDepartureId(order.getDepartureId());
        reserveStub.setTravelerCount(1);
        if (!stripePaymentService.reserveSeatsIfAvailable(reserveStub)) {
            throw new ServiceException("Not enough seats available on this departure");
        }

        HolidaysOrderTraveler traveler = new HolidaysOrderTraveler();
        traveler.setOrderId(id);
        traveler.setTravelerNo(newCount);
        traveler.setPrimaryTraveler(false);
        traveler.setTitle(bo.getTitle());
        traveler.setFirstName(bo.getFirstName());
        traveler.setMiddleName(bo.getMiddleName());
        traveler.setLastName(bo.getLastName());
        traveler.setNoMiddleName(bo.getNoMiddleName());
        traveler.setDateOfBirth(bo.getDateOfBirth());
        traveler.setGender(RoomPricing.normalizeGender(bo.getGender()));
        traveler.setEmail(bo.getEmail());
        traveler.setPhone(bo.getPhone());
        traveler.setPlaceOfBirth(bo.getPlaceOfBirth());
        traveler.setNationality(bo.getNationality());
        traveler.setPassportNumber(bo.getPassportNumber());
        traveler.setPassportExpiryDate(bo.getPassportExpiryDate());
        traveler.setAddress(bo.getAddress());
        traveler.setCity(bo.getCity());
        traveler.setRegion(bo.getRegion());
        traveler.setPostalCode(bo.getPostalCode());
        traveler.setCountry(bo.getCountry());
        travelerMapper.insert(traveler);

        // Same per-person price the order was already booked at - not today's departure price,
        // which may have changed since the original booking.
        int singleRooms = order.getSingleRooms() == null ? 0 : order.getSingleRooms();
        RoomPricing.Result pricing = RoomPricing.calculate(newCount, singleRooms, order.getUnitPrice(), order.getSingleSupplement());
        BigDecimal extrasAmount = order.getExtrasAmount() == null ? BigDecimal.ZERO : order.getExtrasAmount();
        BigDecimal oldTotal = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();
        BigDecimal newTotal = pricing.tourAmount().add(pricing.singleSupplementAmount()).add(extrasAmount);
        order.setTravelerCount(newCount);
        order.setTourAmount(pricing.tourAmount());
        order.setSingleSupplementAmount(pricing.singleSupplementAmount());
        applyPriceDifference(order, oldTotal, newTotal, "TRAVELER_ADDED",
            "Added traveller " + travelerFullName(traveler) + " (" + currentCount + " -> " + newCount + " travellers)");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean removeTraveler(Long id, Long travelerId, RemoveTravelerBo bo) {
        HolidaysOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        requireAmendable(order);
        HolidaysOrderTraveler traveler = travelerMapper.selectById(travelerId);
        if (traveler == null || !traveler.getOrderId().equals(id)) {
            throw new ServiceException("Traveller not found on this order");
        }
        int currentCount = order.getTravelerCount() == null ? 1 : order.getTravelerCount();
        if (currentCount <= 1) {
            throw new ServiceException("Cannot remove the only traveller on an order; cancel the order instead");
        }
        int newCount = currentCount - 1;

        // Removing a traveller is a cancellation, not a free change (#137): the refund follows
        // the existing cancellation policy, same math as quoteCancellation, for 1 traveller.
        LocalDate requestReceivedDate = bo.getRequestReceivedDate() != null ? bo.getRequestReceivedDate()
            : LocalDate.now(CancellationChargeCalculator.REQUEST_TIME_ZONE);
        List<CancellationChargeCalculator.NonRefundableItem> items = bo.getNonRefundableItems() == null
            ? List.of()
            : bo.getNonRefundableItems().stream()
                .map(item -> new CancellationChargeCalculator.NonRefundableItem(item.getLabel(), item.getAmount()))
                .toList();
        BigDecimal suggestedRefund = computeTravelerRemovalRefund(order, currentCount, requestReceivedDate, items);

        travelerMapper.deleteById(travelerId);
        HolidaysOrder releaseStub = new HolidaysOrder();
        releaseStub.setDepartureId(order.getDepartureId());
        releaseStub.setTravelerCount(1);
        stripePaymentService.releaseSeats(releaseStub);

        int singleRooms = order.getSingleRooms() == null ? 0 : order.getSingleRooms();
        boolean roomsCapped = singleRooms > newCount;
        if (roomsCapped) {
            singleRooms = newCount;
        }
        RoomPricing.Result pricing = RoomPricing.calculate(newCount, singleRooms, order.getUnitPrice(), order.getSingleSupplement());
        BigDecimal extrasAmount = order.getExtrasAmount() == null ? BigDecimal.ZERO : order.getExtrasAmount();
        order.setTravelerCount(newCount);
        order.setSingleRooms(singleRooms);
        order.setRoomShare(pricing.roomShare());
        order.setTourAmount(pricing.tourAmount());
        order.setSingleSupplementAmount(pricing.singleSupplementAmount());
        order.setTotalAmount(pricing.tourAmount().add(pricing.singleSupplementAmount()).add(extrasAmount));
        orderMapper.updateById(order);

        StringBuilder note = new StringBuilder("Removed traveller #" + traveler.getTravelerNo()
            + " (" + currentCount + " -> " + newCount + " travellers)");
        if (roomsCapped) {
            note.append("; single rooms reduced to fit (").append(singleRooms).append(')');
        }
        if (suggestedRefund != null && suggestedRefund.signum() > 0) {
            stripeRefundService.createRefund(id, suggestedRefund, "Traveller removed");
            note.append(" - refund of ").append(suggestedRefund).append(' ').append(order.getCurrency())
                .append(" issued per cancellation policy");
        }
        if (RoomPricing.isRoomShare(newCount, singleRooms)) {
            note.append("; remaining travellers are now an odd number - please confirm the room arrangement with the customer");
        }
        eventRecorder.record(id, null, null, "TRAVELER_REMOVED", note.toString(), LoginHelper.getUserId());
        sendAmendmentNotice(order, "a traveller was removed from your booking", null);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean changeRoomArrangement(Long id, RoomArrangementBo bo) {
        HolidaysOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        requireAmendable(order);
        int travelerCount = order.getTravelerCount() == null ? 1 : order.getTravelerCount();
        RoomPricing.Result pricing = RoomPricing.calculate(travelerCount, bo.getSingleRooms(), order.getUnitPrice(), order.getSingleSupplement());
        BigDecimal extrasAmount = order.getExtrasAmount() == null ? BigDecimal.ZERO : order.getExtrasAmount();
        BigDecimal oldTotal = order.getTotalAmount() == null ? BigDecimal.ZERO : order.getTotalAmount();
        BigDecimal newTotal = pricing.tourAmount().add(pricing.singleSupplementAmount()).add(extrasAmount);
        int oldSingleRooms = order.getSingleRooms() == null ? 0 : order.getSingleRooms();
        order.setSingleRooms(pricing.singleRooms());
        order.setRoomShare(pricing.roomShare());
        order.setSingleSupplementAmount(pricing.singleSupplementAmount());
        applyPriceDifference(order, oldTotal, newTotal, "ROOM_ARRANGEMENT_CHANGED",
            "Single rooms changed from " + oldSingleRooms + " to " + pricing.singleRooms() + " (of " + travelerCount + " travellers)");
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean adjustDates(Long id, AdjustDatesBo bo) {
        HolidaysOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        requireAmendable(order);
        if (bo.getDepartureDate() == null && bo.getReturnDate() == null) {
            throw new ServiceException("Provide at least one date to change");
        }
        LocalDate newDeparture = bo.getDepartureDate() != null ? bo.getDepartureDate() : order.getDepartureDate();
        LocalDate newReturn = bo.getReturnDate() != null ? bo.getReturnDate() : order.getReturnDate();
        if (newDeparture != null && newReturn != null && newReturn.isBefore(newDeparture)) {
            throw new ServiceException("Return date cannot be before the departure date");
        }
        LocalDate oldDeparture = order.getDepartureDate();
        LocalDate oldReturn = order.getReturnDate();
        order.setDepartureDate(newDeparture);
        order.setReturnDate(newReturn);
        orderMapper.updateById(order);
        eventRecorder.record(id, null, null, "DATES_ADJUSTED",
            "Dates changed: departure " + oldDeparture + " -> " + newDeparture + ", return " + oldReturn + " -> " + newReturn,
            LoginHelper.getUserId());
        sendAmendmentNotice(order, "your travel dates were updated", null);
        return true;
    }

    @Override
    public com.boxhilltravel.manager.domain.vo.OrderFilterConfigVo getFilterConfig() {
        com.boxhilltravel.manager.domain.vo.OrderFilterConfigVo vo = new com.boxhilltravel.manager.domain.vo.OrderFilterConfigVo();
        vo.setBalanceDueSoonWindowDays(balanceDueSoonWindowDays);
        return vo;
    }

    /** Cancelled/refunded/completed orders can no longer be changed - only an order still in
     * progress toward or during travel can (#137). */
    private void requireAmendable(HolidaysOrder order) {
        Integer status = order.getStatus();
        if (ORDER_STATUS_CANCELLED.equals(status) || ORDER_STATUS_REFUNDED.equals(status) || ORDER_STATUS_COMPLETED.equals(status)) {
            throw new ServiceException("This order cannot be changed");
        }
    }

    /** Applies a free-booking-change price difference (#137): charges the difference via a new
     * pending AMENDMENT payment the customer pays themselves (never auto-charged), or refunds it
     * in full, then logs the change and emails the customer either way. {@code oldTotal} must be
     * captured by the caller before mutating the order. */
    private void applyPriceDifference(HolidaysOrder order, BigDecimal oldTotal, BigDecimal newTotal, String eventType, String changeDescription) {
        order.setTotalAmount(newTotal);
        orderMapper.updateById(order);
        BigDecimal diff = newTotal.subtract(oldTotal).setScale(2, RoundingMode.HALF_UP);
        StringBuilder note = new StringBuilder(changeDescription);
        if (diff.signum() > 0) {
            long amendmentSeq = paymentMapper.selectCount(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
                .eq(HolidaysOrderPayment::getOrderId, order.getId())
                .eq(HolidaysOrderPayment::getPaymentType, PaymentType.AMENDMENT)) + 1;
            HolidaysOrderPayment payment = new HolidaysOrderPayment();
            payment.setOrderId(order.getId());
            payment.setPaymentNo("PAY" + order.getOrderNo() + "-AMD" + amendmentSeq);
            payment.setPaymentMethod("STRIPE_CHECKOUT");
            payment.setPaymentType(PaymentType.AMENDMENT);
            payment.setAmount(diff);
            payment.setCurrency(order.getCurrency());
            payment.setStatus(PaymentStatus.PENDING);
            paymentMapper.insert(payment);
            note.append(" - extra payment of ").append(diff).append(' ').append(order.getCurrency()).append(" required");
        } else if (diff.signum() < 0) {
            BigDecimal refundAmount = diff.abs();
            stripeRefundService.createRefund(order.getId(), refundAmount, eventType);
            note.append(" - refund of ").append(refundAmount).append(' ').append(order.getCurrency()).append(" issued");
        }
        eventRecorder.record(order.getId(), null, null, eventType, note.toString(), LoginHelper.getUserId());
        sendAmendmentNotice(order, changeDescription, diff.signum() == 0 ? null : diff);
    }

    /** Same cancellation-charge math as {@link #quoteCancellation}, for exactly 1 traveller out
     * of {@code travelerCountBeforeRemoval}. Kept separate from quoteCancellation to avoid
     * touching that already-relied-on method while adding this new caller. */
    private BigDecimal computeTravelerRemovalRefund(HolidaysOrder order, int travelerCountBeforeRemoval, LocalDate requestReceivedDate,
                                                      List<CancellationChargeCalculator.NonRefundableItem> items) {
        if (order.getDepartureDate() == null) {
            return BigDecimal.ZERO;
        }
        long daysBeforeDeparture = CancellationChargeCalculator.daysBeforeDeparture(order.getDepartureDate(), requestReceivedDate);
        BigDecimal orderTourAmount = order.getTourAmount() == null ? BigDecimal.ZERO : order.getTourAmount();
        BigDecimal orderPaidAmount = order.getPaidAmount() == null ? BigDecimal.ZERO : order.getPaidAmount();
        BigDecimal perTravelerShare = BigDecimal.ONE.divide(BigDecimal.valueOf(travelerCountBeforeRemoval), 10, RoundingMode.HALF_UP);
        BigDecimal chargeBase = orderTourAmount.multiply(perTravelerShare).setScale(2, RoundingMode.HALF_UP);
        BigDecimal amountConsidered = orderPaidAmount.multiply(perTravelerShare).setScale(2, RoundingMode.HALF_UP);
        items = withTailorMadeNonRefundable(order, items, perTravelerShare);
        CancellationChargeCalculator.Result result = CancellationChargeCalculator.calculate(
            chargeBase, amountConsidered, items, daysBeforeDeparture, order.getPolicyCode());
        return result.suggestedRefund();
    }

    /** Tailor-made orders have no itemized non-refundable proposal lines (#142) - just a single
     * lump sum on the order (from the accepted proposal's "non-refundable" field) - so it's added
     * here as one labelled item, additive to whatever ad-hoc items staff enter for this specific
     * cancellation, scaled by the same per-traveller share as the rest of the charge. */
    private List<CancellationChargeCalculator.NonRefundableItem> withTailorMadeNonRefundable(
            HolidaysOrder order, List<CancellationChargeCalculator.NonRefundableItem> adHocItems, BigDecimal perTravelerShare) {
        if (!OrderType.TAILOR_MADE.equals(order.getOrderType())
            || order.getNonRefundableAmount() == null || order.getNonRefundableAmount().signum() <= 0) {
            return adHocItems;
        }
        BigDecimal share = order.getNonRefundableAmount().multiply(perTravelerShare).setScale(2, RoundingMode.HALF_UP);
        List<CancellationChargeCalculator.NonRefundableItem> combined = new java.util.ArrayList<>(adHocItems);
        combined.add(new CancellationChargeCalculator.NonRefundableItem("Proposal non-refundable amount", share));
        return combined;
    }

    private String travelerFullName(HolidaysOrderTraveler traveler) {
        return StringUtils.trimToEmpty(traveler.getFirstName()) + " " + StringUtils.trimToEmpty(traveler.getLastName());
    }

    /** Emails the customer about any free booking change (#137 item 8), with the extra-payment or
     * refund amount when there is one; {@code diff} is null for a no-cost change like an adjusted
     * date or a replaced traveller. */
    private void sendAmendmentNotice(HolidaysOrder order, String changeDescription, BigDecimal diff) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || StringUtils.isBlank(order.getContactEmail())) {
            return;
        }
        try {
            String link = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/") + "account/orders/" + order.getId();
            StringBuilder html = new StringBuilder();
            html.append("<p>Hi ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getContactName(), "there"))).append(",</p>");
            html.append("<p>Your booking <strong>").append(HtmlUtils.htmlEscape(order.getOrderNo())).append("</strong> has been updated: ")
                .append(HtmlUtils.htmlEscape(changeDescription)).append(". There is no change fee for this.</p>");
            if (diff != null && diff.signum() > 0) {
                html.append("<p>This change has an extra cost of <strong>").append(diff).append(' ').append(HtmlUtils.htmlEscape(order.getCurrency()))
                    .append("</strong>. No automatic charge will be made - please pay it yourself from My bookings.</p>");
            } else if (diff != null && diff.signum() < 0) {
                html.append("<p>This change reduces your booking total; a refund of <strong>").append(diff.abs()).append(' ')
                    .append(HtmlUtils.htmlEscape(order.getCurrency())).append("</strong> has been issued.</p>");
            }
            html.append("<p><a href=\"").append(link).append("\">View your booking</a></p>");
            html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
            MailBuilder.of()
                .to(order.getContactEmail())
                .subject("Your booking " + order.getOrderNo() + " has been updated")
                .html(html.toString())
                .send();
        } catch (Exception ex) {
            // A failed notification email must never break the change it is describing.
            log.warn("Failed to send booking-change email, orderId={}", order.getId(), ex);
        }
    }

    @Override
    public Boolean updateStaffRemark(Long id, String staffRemark) {
        int updated = orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id)
            .set(HolidaysOrder::getStaffRemark, StringUtils.substring(staffRemark, 0, 2000)));
        if (updated == 0) {
            throw new ServiceException("Order not found");
        }
        return true;
    }

    @Override
    public List<HolidaysOrderEventVo> listEvents(Long id) {
        return eventMapper.selectVoList(Wrappers.lambdaQuery(com.boxhilltravel.core.domain.HolidaysOrderEvent.class)
            .eq(com.boxhilltravel.core.domain.HolidaysOrderEvent::getOrderId, id)
            .orderByDesc(com.boxhilltravel.core.domain.HolidaysOrderEvent::getId));
    }

    /** Masks every traveller's passport number unless the caller holds {@link #PII_PERMISSION}.
     * A reveal is logged, since full passport numbers are sensitive personal data (#134). */
    private void maskPassportsIfNeeded(HolidaysOrderVo vo) {
        if (vo.getTravelers() == null || vo.getTravelers().isEmpty()) {
            return;
        }
        if (StpUtil.hasPermission(PII_PERMISSION)) {
            log.info("Full passport numbers revealed for order {} to user {}", vo.getId(), LoginHelper.getUserId());
            return;
        }
        for (HolidaysOrderTravelerVo traveler : vo.getTravelers()) {
            traveler.setPassportNumber(maskPassport(traveler.getPassportNumber()));
        }
    }

    private static String maskPassport(String value) {
        if (StringUtils.isBlank(value)) {
            return value;
        }
        if (value.length() <= 4) {
            return "•".repeat(value.length());
        }
        return value.substring(0, 2) + "•".repeat(value.length() - 4) + value.substring(value.length() - 2);
    }

    /** Sets {@link HolidaysOrderVo#setPassportComplete} on each row for the admin list (#134). */
    private void fillPassportCompleteness(List<HolidaysOrderVo> rows) {
        if (rows.isEmpty()) {
            return;
        }
        List<Long> orderIds = rows.stream().map(HolidaysOrderVo::getId).toList();
        Map<Long, Long> missingByOrderId = new HashMap<>();
        for (Map<String, Object> row : travelerMapper.selectPassportCompletenessByOrderIds(orderIds)) {
            missingByOrderId.put(((Number) row.get("orderId")).longValue(), ((Number) row.get("missing")).longValue());
        }
        for (HolidaysOrderVo row : rows) {
            Long missing = missingByOrderId.get(row.getId());
            // No traveller row at all also counts as incomplete.
            row.setPassportComplete(missing != null && missing == 0);
        }
    }

    private void sendConfirmationEmail(HolidaysOrder order) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || StringUtils.isBlank(order.getContactEmail())) {
            return;
        }
        try {
            String link = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/") + "account/orders/" + order.getId();
            StringBuilder html = new StringBuilder();
            html.append("<p>Hi ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getContactName(), "there"))).append(",</p>");
            html.append("<p>Your booking <strong>").append(HtmlUtils.htmlEscape(order.getOrderNo())).append("</strong> for ")
                .append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getTourName(), "your tour")))
                .append(" is now confirmed.</p>");
            if (order.getDepartureDate() != null) {
                html.append("<p>Departure date: ").append(order.getDepartureDate()).append("</p>");
            }
            if (StringUtils.isNotBlank(order.getPolicyCode())) {
                String policyLink = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/") + "terms#cancellation-refund";
                html.append("<p>This booking's cancellation policy: <strong>").append(HtmlUtils.htmlEscape(order.getPolicyCode()))
                    .append("</strong> (<a href=\"").append(policyLink).append("\">see full terms</a>)</p>");
            }
            html.append("<p><a href=\"").append(link).append("\">View your booking</a></p>");
            html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
            MailBuilder.of()
                .to(order.getContactEmail())
                .subject("Your booking " + order.getOrderNo() + " is confirmed")
                .html(html.toString())
                .send();
        } catch (Exception ex) {
            // A failed confirmation email must never break the confirm/resend action itself.
            log.warn("Failed to send order confirmation email, orderId={}", order.getId(), ex);
        }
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
        boolean balanceFilterSet = StringUtils.isNotBlank(query.getBalanceFilter());
        LambdaQueryWrapper<HolidaysOrder> wrapper = Wrappers.lambdaQuery(HolidaysOrder.class)
            .like(StringUtils.isNotBlank(query.getOrderNo()), HolidaysOrder::getOrderNo, query.getOrderNo())
            .like(StringUtils.isNotBlank(query.getTourName()), HolidaysOrder::getTourName, query.getTourName())
            .eq(query.getStatus() != null, HolidaysOrder::getStatus, query.getStatus())
            // #136: a balance-due filter implies "deposit paid" when no explicit status was asked for.
            .eq(balanceFilterSet && query.getStatus() == null,
                HolidaysOrder::getStatus, OrderStatus.DEPOSIT_PAID.getCode())
            // #152 B13: only applies when no specific status was asked for, so filtering by
            // "Cancelled" explicitly still works.
            .ne(query.getStatus() == null && Boolean.TRUE.equals(query.getExcludeAbandoned()),
                HolidaysOrder::getStatus, ORDER_STATUS_CANCELLED)
            // #134: departure-date range, inclusive.
            .ge(query.getFromDepartureDate() != null, HolidaysOrder::getDepartureDate, query.getFromDepartureDate())
            .le(query.getToDepartureDate() != null, HolidaysOrder::getDepartureDate, query.getToDepartureDate())
            .eq(StringUtils.isNotBlank(query.getOrderType()), HolidaysOrder::getOrderType, query.getOrderType())
            // #238 B11: structured contact detail filters.
            .eq(StringUtils.isNotBlank(query.getContactPreferredMethod()), HolidaysOrder::getContactPreferredMethod, query.getContactPreferredMethod())
            .eq(StringUtils.isNotBlank(query.getContactMessagingApp()), HolidaysOrder::getContactMessagingApp, query.getContactMessagingApp());
        // #136: "balance due soon" = due within the configured window (inclusive); "overdue" =
        // due date already passed. Neither matches a FULL-plan order, which has no due date.
        if (BALANCE_FILTER_OVERDUE.equals(query.getBalanceFilter())) {
            wrapper.isNotNull(HolidaysOrder::getBalanceDueDate)
                .lt(HolidaysOrder::getBalanceDueDate, LocalDate.now());
        } else if (BALANCE_FILTER_DUE_SOON.equals(query.getBalanceFilter())) {
            LocalDate today = LocalDate.now();
            wrapper.isNotNull(HolidaysOrder::getBalanceDueDate)
                .ge(HolidaysOrder::getBalanceDueDate, today)
                .le(HolidaysOrder::getBalanceDueDate, today.plusDays(balanceDueSoonWindowDays));
        }
        if (StringUtils.isNotBlank(query.getCustomerKeyword())) {
            // #134: also matches a traveller's name, not just the account/contact on the order.
            String travelerNamePattern = "%" + query.getCustomerKeyword() + "%";
            wrapper.and(w -> w.like(HolidaysOrder::getCustomerUsername, query.getCustomerKeyword())
                .or()
                .like(HolidaysOrder::getCustomerEmail, query.getCustomerKeyword())
                .or()
                .like(HolidaysOrder::getContactName, query.getCustomerKeyword())
                .or()
                .like(HolidaysOrder::getContactEmail, query.getCustomerKeyword())
                .or()
                .like(HolidaysOrder::getContactPhone, query.getCustomerKeyword())
                .or()
                .exists("SELECT 1 FROM holidays_order_traveler t WHERE t.order_id = holidays_order.id "
                        + "AND (t.first_name LIKE {0} OR t.last_name LIKE {0})",
                    travelerNamePattern));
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
        // #230: return every payment (deposit AND balance, with each one's own paid date), not
        // just the first row - admin needs to see the balance payment too, same as the customer
        // side already does in CustomerOrderServiceImpl.fillChildren.
        List<HolidaysOrderPaymentVo> payments = paymentMapper.selectVoList(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
            .eq(HolidaysOrderPayment::getOrderId, vo.getId())
            .orderByAsc(HolidaysOrderPayment::getId));
        vo.setTravelers(travelers);
        vo.setExtras(extras);
        vo.setPayments(payments);
        // The most recent payment is the one currently relevant (the balance, once a deposit has
        // been paid) (#136).
        vo.setPayment(payments.isEmpty() ? null : payments.get(payments.size() - 1));
        List<HolidaysOrderRefundVo> refunds = refundMapper.selectVoList(Wrappers.lambdaQuery(com.boxhilltravel.core.domain.HolidaysOrderRefund.class)
            .eq(com.boxhilltravel.core.domain.HolidaysOrderRefund::getOrderId, vo.getId())
            .orderByDesc(com.boxhilltravel.core.domain.HolidaysOrderRefund::getId));
        vo.setRefunds(refunds);
    }

}
