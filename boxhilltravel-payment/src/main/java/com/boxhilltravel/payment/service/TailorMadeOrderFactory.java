package com.boxhilltravel.payment.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.config.DepositProperties;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.config.TailorMadeProperties;
import com.boxhilltravel.core.constant.EnquiryPipelineStatus;
import com.boxhilltravel.core.constant.OrderStatus;
import com.boxhilltravel.core.constant.OrderType;
import com.boxhilltravel.core.constant.PaymentPlan;
import com.boxhilltravel.core.constant.PaymentType;
import com.boxhilltravel.core.constant.TravelerDetailsStatus;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.cancellation.CancellationPolicy;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.domain.HolidaysTour;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.core.util.OrderNoGenerator;
import com.boxhilltravel.core.util.TailorMadeDepositCalculator;
import com.boxhilltravel.payment.constant.PaymentStatus;
import com.boxhilltravel.payment.domain.TailorMadeOrderRequest;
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

/**
 * Builds and persists a {@code TAILOR_MADE} order (#142): the one place both the staff "convert
 * enquiry to order" flow ({@code EnquiryServiceImpl}, Step 1) and the customer "accept a
 * proposal" flow (Step 2) create this kind of order, so the money math, no-seat rule and
 * enquiry-linking logic can never drift between the two. Lives in {@code boxhilltravel-payment}
 * rather than {@code boxhilltravel-core} because it needs {@link PaymentStatus}, and both the
 * {@code manager} and {@code customer} modules already depend on this module.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class TailorMadeOrderFactory {

    private final HolidaysOrderMapper orderMapper;
    private final HolidaysOrderPaymentMapper paymentMapper;
    private final HolidaysTourMapper tourMapper;
    private final CustomerContactUsMapper contactUsMapper;
    private final OrderEventRecorder orderEventRecorder;
    private final EnquiryEventRecorder enquiryEventRecorder;
    private final DepositProperties depositProperties;
    private final TailorMadeProperties tailorMadeProperties;
    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;

    public record Result(Long orderId, String orderNo) {
    }

    @Transactional(rollbackFor = Exception.class)
    public Result createOrder(CustomerContactUs enquiry, TailorMadeOrderRequest request) {
        if (!request.getEndDate().isAfter(request.getStartDate()) && !request.getEndDate().isEqual(request.getStartDate())) {
            throw new ServiceException("End date cannot be before the start date");
        }
        ensureNoLiveOrder(enquiry);

        HolidaysOrder order = new HolidaysOrder();
        order.setCustomerUserId(request.getCustomer().getUserId());
        order.setCustomerUsername(request.getCustomer().getUserName());
        order.setCustomerEmail(StringUtils.isNotBlank(request.getCustomer().getEmail())
            ? request.getCustomer().getEmail() : request.getCustomer().getUserName());
        order.setTourId(request.getTourId());
        order.setTourName(StringUtils.trim(request.getTripTitle()));
        if (request.getTourId() != null) {
            HolidaysTour tour = tourMapper.selectById(request.getTourId());
            if (tour != null) {
                order.setTourCode(tour.getCode());
                order.setTourCoverImage(tour.getCoverImage());
            }
        }
        order.setDepartureId(null);
        order.setDepartureDate(request.getStartDate());
        order.setReturnDate(request.getEndDate());
        order.setTravelerCount(request.getTravelerCount());
        order.setCurrency(request.getCurrency().toUpperCase(java.util.Locale.ROOT));
        BigDecimal totalAmount = request.getTotalAmount().setScale(2, RoundingMode.HALF_UP);
        order.setTourAmount(totalAmount);
        order.setExtrasAmount(BigDecimal.ZERO);
        order.setTotalAmount(totalAmount);
        order.setUnitPrice(totalAmount.divide(BigDecimal.valueOf(request.getTravelerCount()), 2, RoundingMode.HALF_UP));
        order.setPaidAmount(BigDecimal.ZERO);
        order.setRefundedAmount(BigDecimal.ZERO);
        order.setStatus(OrderStatus.PENDING_PAYMENT.getCode());
        order.setOrderType(OrderType.TAILOR_MADE);
        order.setEnquiryId(enquiry.getId());
        order.setProposalVersionId(request.getProposalVersionId());
        order.setNonRefundableAmount(request.getNonRefundableAmount() == null
            ? BigDecimal.ZERO : request.getNonRefundableAmount().setScale(2, RoundingMode.HALF_UP));
        // Reuses the existing cancellation-policy-code column (#158) rather than adding a second
        // one. Tailor-made trips are charged under the same standard band table as fixed tours
        // (issue #142 comment, 2026-12-10) plus the order's own non-refundable amount, so this
        // holds a real, resolvable policy code like every other order's - not a sentinel string -
        // for correct display and so a future cheaper-table grandfather comparison still works.
        order.setPolicyCode(CancellationPolicy.current().code());
        order.setContactName(StringUtils.trim(request.getContactName()));
        order.setContactEmail(StringUtils.trim(request.getContactEmail()));
        order.setContactPhone(StringUtils.trim(request.getContactPhone()));
        order.setTermsAccepted(request.isTermsAccepted());
        order.setRemark(StringUtils.trim(request.getRemark()));
        order.setTravelerStatus(TravelerDetailsStatus.INCOMPLETE);
        order.setTravelerLockDeadline(order.getDepartureDate().minusDays(30));
        order.setPaymentDeadline(request.getPaymentDeadline());
        applyPaymentPlan(order, request, totalAmount);

        OrderNoGenerator.insertWithUniqueNo(orderMapper, order);
        insertPayment(order);
        orderEventRecorder.record(order.getId(), null, order.getStatus(), "ORDER_CREATED",
            "Tailor-made order created from enquiry #" + enquiry.getId(), LoginHelper.getUserId());

        linkEnquiryToOrder(enquiry, order);
        sendPayLinkEmail(order);

        return new Result(order.getId(), order.getOrderNo());
    }

    private void ensureNoLiveOrder(CustomerContactUs enquiry) {
        if (enquiry.getOrderId() == null) {
            return;
        }
        HolidaysOrder existing = orderMapper.selectById(enquiry.getOrderId());
        if (existing != null && !OrderStatus.CANCELLED.is(existing.getStatus())) {
            throw new ServiceException("This enquiry already has an order (" + existing.getOrderNo() + ")");
        }
    }

    /** Never trusts the caller's requested plan directly: a DEPOSIT request is recomputed the
     * same way as customer checkout (#136) and refused, rather than silently downgraded, when it
     * is not actually eligible - the trip starts too soon, or the deposit would already cover the
     * total. */
    private void applyPaymentPlan(HolidaysOrder order, TailorMadeOrderRequest request, BigDecimal totalAmount) {
        if (!PaymentPlan.DEPOSIT.equalsIgnoreCase(request.getPaymentPlanRequested())) {
            order.setPaymentPlan(PaymentPlan.FULL);
            return;
        }
        BigDecimal perPerson = tailorMadeProperties.getDepositPerPerson() != null
            ? tailorMadeProperties.getDepositPerPerson() : depositProperties.getPerPersonAmount();
        TailorMadeDepositCalculator.Result deposit = TailorMadeDepositCalculator.calculate(
            request.getTravelerCount(), totalAmount, order.getNonRefundableAmount(), perPerson,
            order.getDepartureDate(), LocalDate.now(), depositProperties.getBalanceDueDaysBeforeDeparture());
        if (!deposit.depositAllowed()) {
            throw new ServiceException("A deposit is not available for this trip (it starts too soon, or the deposit would already cover the full amount). Please choose Full payment.");
        }
        order.setPaymentPlan(PaymentPlan.DEPOSIT);
        order.setDepositAmount(deposit.depositNow());
        order.setBalanceAmount(deposit.balance());
        order.setBalanceDueDate(deposit.balanceDueDate());
    }

    private void insertPayment(HolidaysOrder order) {
        boolean deposit = PaymentPlan.DEPOSIT.equals(order.getPaymentPlan());
        HolidaysOrderPayment payment = new HolidaysOrderPayment();
        payment.setOrderId(order.getId());
        payment.setPaymentNo("PAY" + order.getOrderNo());
        payment.setPaymentMethod("STRIPE_CHECKOUT");
        payment.setPaymentType(deposit ? PaymentType.DEPOSIT : PaymentType.FULL);
        payment.setAmount(deposit ? order.getDepositAmount() : order.getTotalAmount());
        payment.setCurrency(order.getCurrency());
        payment.setStatus(PaymentStatus.PENDING);
        paymentMapper.insert(payment);
    }

    private void linkEnquiryToOrder(CustomerContactUs enquiry, HolidaysOrder order) {
        String fromStatus = StringUtils.blankToDefault(enquiry.getPipelineStatus(), EnquiryPipelineStatus.NEW.name());
        contactUsMapper.update(null, Wrappers.lambdaUpdate(CustomerContactUs.class)
            .set(CustomerContactUs::getOrderId, order.getId())
            .set(CustomerContactUs::getPipelineStatus, EnquiryPipelineStatus.ACCEPTED.name())
            .set(enquiry.getCustomerUserId() == null, CustomerContactUs::getCustomerUserId, order.getCustomerUserId())
            .set(CustomerContactUs::getUpdateTime, LocalDateTime.now())
            .eq(CustomerContactUs::getId, enquiry.getId()));
        enquiryEventRecorder.record(enquiry.getId(), "SYSTEM", "Converted to order " + order.getOrderNo(),
            fromStatus, EnquiryPipelineStatus.ACCEPTED.name(), LoginHelper.getUserId());
    }

    private void sendPayLinkEmail(HolidaysOrder order) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || StringUtils.isBlank(order.getContactEmail())) {
            return;
        }
        try {
            boolean deposit = PaymentPlan.DEPOSIT.equals(order.getPaymentPlan());
            BigDecimal dueNow = deposit ? order.getDepositAmount() : order.getTotalAmount();
            String link = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/") + "account/orders/" + order.getId();
            StringBuilder html = new StringBuilder();
            html.append("<p>Hi ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getContactName(), "there"))).append(",</p>");
            html.append("<p>Here is your tailor-made trip: <strong>").append(HtmlUtils.htmlEscape(order.getTourName())).append("</strong>.</p>");
            html.append("<p>Amount due now: <strong>").append(dueNow).append(' ').append(HtmlUtils.htmlEscape(order.getCurrency())).append("</strong>");
            if (deposit) {
                html.append(" (balance of ").append(order.getBalanceAmount()).append(' ').append(HtmlUtils.htmlEscape(order.getCurrency()))
                    .append(" due by ").append(order.getBalanceDueDate()).append(")");
            }
            html.append(".</p>");
            html.append("<p>Please pay by <strong>").append(order.getPaymentDeadline()).append("</strong>.</p>");
            html.append("<p><a href=\"").append(link).append("\">View and pay</a></p>");
            html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
            MailBuilder.of()
                .to(order.getContactEmail())
                .subject("Your tailor-made trip: " + order.getOrderNo())
                .html(html.toString())
                .send();
        } catch (Exception ex) {
            log.warn("Failed to send the tailor-made pay-link email, orderId={}", order.getId(), ex);
        }
    }

}
