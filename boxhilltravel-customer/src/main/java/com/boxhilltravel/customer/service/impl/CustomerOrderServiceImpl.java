package com.boxhilltravel.customer.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.constant.ContactPreferenceConstants;
import com.boxhilltravel.core.config.DepositProperties;
import com.boxhilltravel.core.constant.OrderStatus;
import com.boxhilltravel.core.constant.PaymentPlan;
import com.boxhilltravel.core.constant.PaymentType;
import com.boxhilltravel.core.constant.TravelerDetailsStatus;
import com.boxhilltravel.core.util.DepositCalculator;
import com.boxhilltravel.core.util.RoomPricing;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderDocument;
import com.boxhilltravel.core.domain.HolidaysOrderEvent;
import com.boxhilltravel.core.domain.HolidaysOrderExtra;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.domain.HolidaysOrderTraveler;
import com.boxhilltravel.core.domain.cancellation.CancellationPolicy;
import com.boxhilltravel.core.domain.vo.CustomerSafeOrderEventVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderDocumentVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderExtraVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderPaymentVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderRefundVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderTravelerVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderDocumentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderEventMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderExtraMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderRefundMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderTravelerMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.core.util.TravelerDetailsChecker;
import com.boxhilltravel.customer.domain.bo.CheckoutQuoteBo;
import com.boxhilltravel.customer.domain.bo.CreateOrderBo;
import com.boxhilltravel.customer.domain.bo.CustomerTravelerPassportBo;
import com.boxhilltravel.customer.domain.vo.HolidaysOrderReceiptVo;
import com.boxhilltravel.customer.domain.vo.OrderListItemVo;
import com.boxhilltravel.customer.service.ICustomerOrderService;
import com.boxhilltravel.payment.constant.PaymentStatus;
import com.boxhilltravel.payment.domain.vo.PaymentCheckoutVo;
import com.boxhilltravel.payment.config.StripeProperties;
import com.boxhilltravel.payment.service.StripePaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.json.utils.JsonUtils;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.satoken.utils.LoginHelper;
import org.dromara.system.domain.vo.SysUserVo;
import org.dromara.system.service.ISysUserService;
import org.springframework.web.util.HtmlUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Customer order service implementation.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class CustomerOrderServiceImpl implements ICustomerOrderService {

    private static final Integer ORDER_STATUS_PENDING_PAYMENT = 0;

    /** Caps how many unpaid holds one customer can have open at once (#152 B3). */
    private static final long MAX_PENDING_ORDERS_PER_CUSTOMER = 3;

    // Uppercase letters and digits without easily-confused characters (0/O, 1/I/L, 5/S, 2/Z, 8/B)
    private static final String ORDER_NO_ALPHABET = "34679ACDEFGHJKMNPQRTUVWXY";
    private static final int ORDER_NO_LENGTH = 6;
    private static final int ORDER_NO_MAX_ATTEMPTS = 10;
    private static final SecureRandom ORDER_NO_RANDOM = new SecureRandom();

    private final CheckoutServiceImpl checkoutService;
    private final ISysUserService userService;
    private final HolidaysOrderMapper orderMapper;
    private final HolidaysOrderTravelerMapper travelerMapper;
    private final OrderEventRecorder eventRecorder;
    private final HolidaysOrderEventMapper eventMapper;
    private final HolidaysOrderExtraMapper extraMapper;
    private final HolidaysOrderPaymentMapper paymentMapper;
    private final HolidaysOrderRefundMapper refundMapper;
    private final HolidaysOrderDocumentMapper documentMapper;
    private final HolidaysDepartureMapper departureMapper;
    private final StripePaymentService stripePaymentService;
    private final StripeProperties stripeProperties;
    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;
    private final DepositProperties depositProperties;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public HolidaysOrderVo create(CreateOrderBo bo) {
        Long userId = LoginHelper.getUserId();
        SysUserVo user = userService.selectUserById(userId);
        if (user == null) {
            throw new ServiceException("User not found");
        }
        validateCreateOrder(bo);
        HolidaysOrder existingPending = findPendingOrderForDeparture(userId, bo.getDepartureId());
        if (existingPending != null) {
            return queryById(existingPending.getId());
        }
        enforcePendingOrderCap(userId);
        CheckoutServiceImpl.QuoteContext quote = checkoutService.buildQuoteContext(bo);
        validatePassportExpiry(bo.getTravelers(), quote.departure().getReturnDate());
        // roomShare is always computed server-side; any client value is ignored
        RoomPricing.validateRoomShareGender(quote.roomShare(),
            bo.getTravelers().stream().map(CreateOrderBo.TravelerBo::getGender).toList());
        reserveDepartureSeats(quote);

        HolidaysOrder order = new HolidaysOrder();
        order.setCustomerUserId(userId);
        order.setCustomerUsername(user.getUserName());
        order.setCustomerEmail(StringUtils.isNotBlank(user.getEmail()) ? user.getEmail() : user.getUserName());
        order.setTourId(quote.tour().getId());
        order.setTourCode(quote.tour().getCode());
        order.setTourName(quote.tour().getName());
        order.setTourCoverImage(quote.tour().getCoverImage());
        order.setDepartureId(quote.departure().getId());
        order.setDepartureDate(quote.departure().getDepartureDate());
        order.setReturnDate(quote.departure().getReturnDate());
        order.setTravelerCount(quote.travelerCount());
        order.setCurrency(quote.currency());
        order.setUnitPrice(quote.unitPrice());
        order.setTourAmount(quote.tourAmount());
        order.setSingleRooms(quote.singleRooms());
        order.setRoomShare(quote.roomShare());
        order.setSingleSupplement(quote.singleSupplement());
        order.setSingleSupplementAmount(quote.singleSupplementAmount());
        order.setExtrasAmount(quote.extrasAmount());
        order.setTotalAmount(quote.totalAmount());
        order.setPaidAmount(BigDecimal.ZERO);
        order.setRefundedAmount(BigDecimal.ZERO);
        order.setStatus(ORDER_STATUS_PENDING_PAYMENT);
        order.setPaymentDeadline(LocalDateTime.now().plusMinutes(stripeProperties.getPaymentExpireMinutes()));
        fillContact(order, bo.getContact());
        order.setTermsAccepted(bo.getTermsAccepted());
        order.setRemark(StringUtils.trim(bo.getRemark()));
        // #33: a tour marked with its own policy is charged under that one; everything else
        // keeps getting the current standard policy, same as before this tour-level override existed.
        order.setPolicyCode(CancellationPolicy.forTour(quote.tour().getCancellationPolicyCode()).code());
        applyPaymentPlan(order, bo, quote);
        // #79: starts PENDING_CONFIRMATION only when every traveller's passport is already on
        // file; otherwise INCOMPLETE until the customer adds it (#55).
        boolean allComplete = bo.getTravelers().stream()
            .allMatch(traveler -> StringUtils.isNotBlank(traveler.getPassportNumber()) && traveler.getPassportExpiryDate() != null);
        order.setTravelerStatus(allComplete ? TravelerDetailsStatus.PENDING_CONFIRMATION : TravelerDetailsStatus.INCOMPLETE);
        if (order.getDepartureDate() != null) {
            order.setTravelerLockDeadline(order.getDepartureDate().minusDays(30));
        }
        insertOrderWithUniqueNo(order);

        insertTravelers(order.getId(), bo.getTravelers());
        insertExtras(order.getId(), bo.getTravelExtras(), quote.departure().getDepartureDate(), quote.departure().getReturnDate());
        insertPayment(order);
        return queryById(order.getId());
    }

    /**
     * Resolves whether this booking actually gets the deposit plan the customer asked for, and
     * stamps the order accordingly. Eligibility is always recomputed server-side (#136): what the
     * client sent in {@code bo.getPaymentPlan()} is only ever a request, never trusted directly.
     */
    private void applyPaymentPlan(HolidaysOrder order, CreateOrderBo bo, CheckoutServiceImpl.QuoteContext quote) {
        boolean requestedDeposit = PaymentPlan.DEPOSIT.equalsIgnoreCase(StringUtils.trim(bo.getPaymentPlan()));
        if (!requestedDeposit) {
            order.setPaymentPlan(PaymentPlan.FULL);
            return;
        }
        BigDecimal tourDepositOverride = quote.tour().getDepositPerPerson();
        BigDecimal depositPerPerson = tourDepositOverride != null
            ? tourDepositOverride : depositProperties.getPerPersonAmount();
        // #230: the configured default is USD 500; don't offer it on a non-USD tour that has no
        // currency-specific override, since that would silently charge the wrong amount.
        DepositCalculator.Result deposit = DepositCalculator.canOfferDeposit(tourDepositOverride != null, quote.currency())
            ? DepositCalculator.calculate(quote.travelerCount(), quote.totalAmount(),
                depositPerPerson, quote.departure().getDepartureDate(), LocalDate.now(), depositProperties.getBalanceDueDaysBeforeDeparture())
            : new DepositCalculator.Result(false, depositPerPerson, null, null, null);
        if (!deposit.eligible()) {
            throw new ServiceException("A deposit is not available for this booking; please pay in full");
        }
        order.setPaymentPlan(PaymentPlan.DEPOSIT);
        order.setDepositAmount(deposit.depositAmount());
        order.setBalanceAmount(deposit.balanceAmount());
        order.setBalanceDueDate(deposit.balanceDueDate());
    }

    @Override
    public HolidaysOrderVo queryById(Long id) {
        Long userId = LoginHelper.getUserId();
        HolidaysOrderVo vo = orderMapper.selectVoOne(Wrappers.lambdaQuery(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id)
            .eq(HolidaysOrder::getCustomerUserId, userId));
        if (vo == null) {
            throw new ServiceException("Order not found");
        }
        fillChildren(vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateTravelerPassport(Long id, Long travelerId, CustomerTravelerPassportBo bo) {
        HolidaysOrder order = orderMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id)
            .eq(HolidaysOrder::getCustomerUserId, LoginHelper.getUserId()));
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        Integer status = order.getStatus();
        if (OrderStatus.CANCELLED.is(status) || OrderStatus.REFUNDED.is(status) || OrderStatus.COMPLETED.is(status)) {
            throw new ServiceException("This booking can no longer be edited");
        }
        if (TravelerDetailsStatus.CONFIRMED.equals(order.getTravelerStatus())) {
            throw new ServiceException("Traveller details are confirmed and locked. Contact us if something needs to change.");
        }
        if (bo.getPassportExpiryDate().isBefore(order.getReturnDate() != null ? order.getReturnDate() : LocalDate.now())) {
            throw new ServiceException("This passport will have expired before the return date");
        }
        HolidaysOrderTraveler traveler = travelerMapper.selectById(travelerId);
        if (traveler == null || !traveler.getOrderId().equals(id)) {
            throw new ServiceException("Traveller not found on this booking");
        }
        traveler.setPassportNumber(bo.getPassportNumber());
        traveler.setPassportExpiryDate(bo.getPassportExpiryDate());
        if (StringUtils.isNotBlank(bo.getNationality())) {
            traveler.setNationality(bo.getNationality());
        }
        if (bo.getDateOfBirth() != null) {
            traveler.setDateOfBirth(bo.getDateOfBirth());
        }
        if (StringUtils.isNotBlank(bo.getPlaceOfBirth())) {
            traveler.setPlaceOfBirth(bo.getPlaceOfBirth());
        }
        travelerMapper.updateById(traveler);
        eventRecorder.record(id, null, null, "TRAVELER_EDITED",
            "Traveller #" + traveler.getTravelerNo() + " passport details added by the customer", null);
        recomputeTravelerStatus(id);
        return true;
    }

    /** INCOMPLETE -> PENDING_CONFIRMATION once every traveller has a passport on file. Never
     * touches an order that is already CONFIRMED (#79). */
    private void recomputeTravelerStatus(Long orderId) {
        HolidaysOrder order = orderMapper.selectById(orderId);
        if (order == null || TravelerDetailsStatus.CONFIRMED.equals(order.getTravelerStatus())) {
            return;
        }
        List<HolidaysOrderTraveler> travelers = travelerMapper.selectList(Wrappers.lambdaQuery(HolidaysOrderTraveler.class)
            .eq(HolidaysOrderTraveler::getOrderId, orderId));
        String newStatus = TravelerDetailsChecker.allComplete(travelers)
            ? TravelerDetailsStatus.PENDING_CONFIRMATION
            : TravelerDetailsStatus.INCOMPLETE;
        if (!newStatus.equals(order.getTravelerStatus())) {
            orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
                .eq(HolidaysOrder::getId, orderId)
                .set(HolidaysOrder::getTravelerStatus, newStatus));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean confirmTravelerDetails(Long id) {
        HolidaysOrder order = orderMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id)
            .eq(HolidaysOrder::getCustomerUserId, LoginHelper.getUserId()));
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        if (TravelerDetailsStatus.CONFIRMED.equals(order.getTravelerStatus())) {
            throw new ServiceException("Traveller details are already confirmed");
        }
        List<HolidaysOrderTraveler> travelers = travelerMapper.selectList(Wrappers.lambdaQuery(HolidaysOrderTraveler.class)
            .eq(HolidaysOrderTraveler::getOrderId, id));
        if (!TravelerDetailsChecker.allComplete(travelers)) {
            throw new ServiceException("Every traveller needs a passport number and expiry date before you can confirm");
        }
        for (HolidaysOrderTraveler traveler : travelers) {
            if (!TravelerDetailsChecker.passportValidSixMonthsAfterReturn(traveler.getPassportExpiryDate(), order.getReturnDate())) {
                throw new ServiceException("Traveller #" + traveler.getTravelerNo()
                    + "'s passport must be valid for at least 6 months after the return date");
            }
            if (!TravelerDetailsChecker.isLatinName(traveler.getFirstName()) || !TravelerDetailsChecker.isLatinName(traveler.getLastName())
                || !TravelerDetailsChecker.isLatinName(traveler.getMiddleName())) {
                throw new ServiceException("Traveller #" + traveler.getTravelerNo() + "'s name must use Latin letters, matching the passport");
            }
        }
        Long userId = LoginHelper.getUserId();
        orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id)
            .set(HolidaysOrder::getTravelerStatus, TravelerDetailsStatus.CONFIRMED)
            .set(HolidaysOrder::getTravelerConfirmedAt, LocalDateTime.now())
            .set(HolidaysOrder::getTravelerConfirmedBy, userId));
        eventRecorder.record(id, null, null, "TRAVELER_DETAILS_CONFIRMED",
            "Customer confirmed and locked traveller details", userId);
        sendTravelerConfirmationEmail(order, travelers);
        return true;
    }

    private void sendTravelerConfirmationEmail(HolidaysOrder order, List<HolidaysOrderTraveler> travelers) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled()) || StringUtils.isBlank(order.getContactEmail())) {
            return;
        }
        try {
            StringBuilder html = new StringBuilder();
            html.append("<p>Hi ").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(order.getContactName(), "there"))).append(",</p>");
            html.append("<p>Thanks for confirming the traveller details for booking <strong>")
                .append(HtmlUtils.htmlEscape(order.getOrderNo())).append("</strong>. These are now locked and can only be changed by our team.</p>");
            html.append("<table border=\"0\" cellpadding=\"6\"><tr><th align=\"left\">Traveller</th><th align=\"left\">Passport</th><th align=\"left\">Expiry</th></tr>");
            for (HolidaysOrderTraveler traveler : travelers) {
                String fullName = (StringUtils.defaultIfBlank(traveler.getFirstName(), "") + " " + StringUtils.defaultIfBlank(traveler.getLastName(), "")).trim();
                html.append("<tr><td>").append(HtmlUtils.htmlEscape(fullName))
                    .append("</td><td>").append(HtmlUtils.htmlEscape(StringUtils.defaultIfBlank(traveler.getPassportNumber(), "-")))
                    .append("</td><td>").append(traveler.getPassportExpiryDate()).append("</td></tr>");
            }
            html.append("</table>");
            String link = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/") + "account/orders/" + order.getId();
            html.append("<p><a href=\"").append(link).append("\">View your booking</a></p>");
            html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
            MailBuilder.of()
                .to(order.getContactEmail())
                .subject("Traveller details confirmed for " + order.getOrderNo())
                .html(html.toString())
                .send();
        } catch (Exception ex) {
            log.warn("Failed to send traveller-confirmation email, orderId={}", order.getId(), ex);
        }
    }

    @Override
    public List<HolidaysOrderDocumentVo> listDocuments(Long id) {
        // queryById already checks the order belongs to the current customer
        queryById(id);
        return documentMapper.lambda()
            .eq(HolidaysOrderDocument::getOrderId, id)
            .orderByDesc(HolidaysOrderDocument::getCreateTime)
            .voList();
    }

    @Override
    public HolidaysOrderReceiptVo receipt(Long id) {
        HolidaysOrderVo order = queryById(id);
        HolidaysOrderPaymentVo payment = order.getPayment();
        boolean paid = payment != null && (PaymentStatus.PAID.equals(payment.getStatus())
            || PaymentStatus.PARTIALLY_REFUNDED.equals(payment.getStatus())
            || PaymentStatus.REFUNDED.equals(payment.getStatus()));
        if (!paid) {
            throw new ServiceException("No payment found for this order yet");
        }
        HolidaysOrderReceiptVo receipt = new HolidaysOrderReceiptVo();
        receipt.setReceiptNumber(order.getOrderNo() + "-R1");
        receipt.setOrderNo(order.getOrderNo());
        receipt.setPaymentNo(payment.getPaymentNo());
        receipt.setPaidTime(payment.getPaidTime());
        receipt.setPaymentMethod(payment.getPaymentMethod());
        receipt.setCurrency(order.getCurrency());
        receipt.setAmountPaid(payment.getAmount());
        receipt.setRefundedAmount(order.getRefundedAmount());
        receipt.setTourName(order.getTourName());
        receipt.setTourCode(order.getTourCode());
        receipt.setDepartureDate(order.getDepartureDate());
        receipt.setReturnDate(order.getReturnDate());
        receipt.setTravelerCount(order.getTravelerCount());
        receipt.setBilledToName(order.getContactName());
        receipt.setBilledToEmail(order.getContactEmail());
        receipt.setGeneratedAt(LocalDateTime.now());
        return receipt;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentCheckoutVo pay(Long id) {
        return stripePaymentService.createCheckoutSession(id, LoginHelper.getUserId());
    }

    @Override
    public PageResult<OrderListItemVo> queryMyOrders(PageQuery pageQuery, Integer status) {
        Page<HolidaysOrder> page = orderMapper.selectPage(pageQuery.build(), Wrappers.lambdaQuery(HolidaysOrder.class)
            .eq(HolidaysOrder::getCustomerUserId, LoginHelper.getUserId())
            .eq(status != null, HolidaysOrder::getStatus, status)
            .orderByDesc(HolidaysOrder::getCreateTime)
            .orderByDesc(HolidaysOrder::getId));
        List<OrderListItemVo> rows = page.getRecords().stream().map(this::toListItemVo).toList();
        return PageResult.build(rows, page.getTotal());
    }

    private void validateCreateOrder(CreateOrderBo bo) {
        if (bo == null) {
            throw new ServiceException("Order request is required");
        }
        if (!Boolean.TRUE.equals(bo.getTermsAccepted())) {
            throw new ServiceException("Please accept the terms before booking");
        }
        if (bo.getTravelers() == null || bo.getTravelers().size() != bo.getTravelerCount()) {
            throw new ServiceException("Traveler count does not match traveler information");
        }
    }

    /** A passport that expires before the trip is back is an unbookable itinerary (#152 B7). */
    private void validatePassportExpiry(List<CreateOrderBo.TravelerBo> travelers, LocalDate returnDate) {
        if (travelers == null || returnDate == null) {
            return;
        }
        for (CreateOrderBo.TravelerBo traveler : travelers) {
            if (traveler.getPassportExpiryDate() != null && traveler.getPassportExpiryDate().isBefore(returnDate)) {
                throw new ServiceException("One or more passports will have expired before the return date");
            }
        }
    }

    private void reserveDepartureSeats(CheckoutServiceImpl.QuoteContext quote) {
        int travelerCount = quote.travelerCount();
        int updated = departureMapper.update(null, Wrappers.lambdaUpdate(HolidaysDeparture.class)
            .setSql("booked_count = COALESCE(booked_count, 0) + {0}", travelerCount)
            .setSql("available_count = available_count - {0}", travelerCount)
            .eq(HolidaysDeparture::getId, quote.departure().getId())
            .eq(HolidaysDeparture::getTourId, quote.tour().getId())
            .eq(HolidaysDeparture::getStatus, 1)
            .isNotNull(HolidaysDeparture::getAvailableCount)
            .ge(HolidaysDeparture::getAvailableCount, travelerCount));
        if (updated == 0) {
            throw new ServiceException("Not enough seats available");
        }

        HolidaysDeparture latest = departureMapper.selectById(quote.departure().getId());
        if (latest != null && Long.valueOf(0L).equals(latest.getAvailableCount())) {
            departureMapper.update(null, Wrappers.lambdaUpdate(HolidaysDeparture.class)
                .set(HolidaysDeparture::getStatus, 2)
                .eq(HolidaysDeparture::getId, quote.departure().getId())
                .eq(HolidaysDeparture::getStatus, 1)
                .eq(HolidaysDeparture::getAvailableCount, 0));
        }
    }

    private void fillContact(HolidaysOrder order, CreateOrderBo.ContactBo contact) {
        order.setContactName(StringUtils.trim(contact.getName()));
        order.setContactEmail(StringUtils.trim(contact.getEmail()));
        order.setContactPhone(StringUtils.trim(contact.getPhone()));
        order.setContactAddress(StringUtils.trim(contact.getAddress()));
        order.setContactCity(StringUtils.trim(contact.getCity()));
        order.setContactRegion(StringUtils.trim(contact.getRegion()));
        order.setContactPostalCode(StringUtils.trim(contact.getPostalCode()));
        order.setContactCountry(StringUtils.trim(contact.getCountry()));
        String messagingApp = StringUtils.blankToDefault(StringUtils.trim(contact.getMessagingApp()), null);
        order.setContactMessagingApp(messagingApp);
        // Clear the app name/ID when no app is selected, so a cleared app doesn't leave a stale ID behind
        order.setContactMessagingAppName(messagingApp == null ? null : StringUtils.trim(contact.getMessagingAppName()));
        order.setContactMessagingId(messagingApp == null ? null : StringUtils.trim(contact.getMessagingId()));
        order.setContactPreferredMethod(StringUtils.blankToDefault(StringUtils.trim(contact.getPreferredContactMethod()), ContactPreferenceConstants.DEFAULT_PREFERRED_CONTACT_METHOD));
        order.setContactBestTime(StringUtils.trim(contact.getBestContactTime()));
    }

    private void insertTravelers(Long orderId, List<CreateOrderBo.TravelerBo> travelers) {
        int travelerNo = 1;
        for (CreateOrderBo.TravelerBo item : travelers) {
            HolidaysOrderTraveler traveler = new HolidaysOrderTraveler();
            traveler.setOrderId(orderId);
            traveler.setTravelerNo(travelerNo);
            traveler.setPrimaryTraveler(Boolean.TRUE.equals(item.getPrimaryTraveler()) || travelerNo == 1);
            traveler.setTitle(StringUtils.trim(item.getTitle()));
            traveler.setGender(RoomPricing.normalizeGender(item.getGender()));
            traveler.setFirstName(StringUtils.trim(item.getFirstName()));
            traveler.setMiddleName(StringUtils.trim(item.getMiddleName()));
            traveler.setLastName(StringUtils.trim(item.getLastName()));
            traveler.setNoMiddleName(item.getNoMiddleName());
            traveler.setDateOfBirth(item.getDateOfBirth());
            traveler.setEmail(StringUtils.trim(item.getEmail()));
            traveler.setPhone(StringUtils.trim(item.getPhone()));
            traveler.setPlaceOfBirth(StringUtils.trim(item.getPlaceOfBirth()));
            traveler.setNationality(StringUtils.trim(item.getNationality()));
            traveler.setPassportNumber(StringUtils.trim(item.getPassportNumber()));
            traveler.setPassportExpiryDate(item.getPassportExpiryDate());
            traveler.setAddress(StringUtils.trim(item.getAddress()));
            traveler.setCity(StringUtils.trim(item.getCity()));
            traveler.setRegion(StringUtils.trim(item.getRegion()));
            traveler.setPostalCode(StringUtils.trim(item.getPostalCode()));
            traveler.setCountry(StringUtils.trim(item.getCountry()));
            travelerMapper.insert(traveler);
            travelerNo++;
        }
    }

    private void insertExtras(Long orderId, CheckoutQuoteBo.TravelExtrasBo travelExtras, LocalDate departureDate, LocalDate returnDate) {
        if (departureDate == null || returnDate == null) {
            return;
        }
        LocalDate arriveDate = travelExtras == null || travelExtras.getArriveDate() == null ? departureDate : travelExtras.getArriveDate();
        LocalDate departDate = travelExtras == null || travelExtras.getDepartDate() == null ? returnDate : travelExtras.getDepartDate();
        if (arriveDate.isAfter(departureDate)) {
            throw new ServiceException("Arrive date cannot be later than the tour departure date");
        }
        if (departDate.isBefore(returnDate)) {
            throw new ServiceException("Depart date cannot be earlier than the tour return date");
        }
        if (arriveDate.isBefore(departureDate)) {
            insertTravelRequest(orderId, "TRAVEL_ARRIVE_EARLIER", "Arrive earlier", departureDate, arriveDate);
        }
        if (departDate.isAfter(returnDate)) {
            insertTravelRequest(orderId, "TRAVEL_DEPART_LATER", "Depart later", returnDate, departDate);
        }
    }

    private void insertTravelRequest(Long orderId, String type, String title, LocalDate baseDate, LocalDate requestedDate) {
        HolidaysOrderExtra extra = new HolidaysOrderExtra();
        extra.setOrderId(orderId);
        extra.setExtraType(type);
        extra.setTitle(title);
        extra.setAmount(BigDecimal.ZERO);
        extra.setQuantity(1);
        extra.setMetadata(JsonUtils.toJsonString(Map.of(
            "baseDate", baseDate,
            "requestedDate", requestedDate
        )));
        extraMapper.insert(extra);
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

    private void fillChildren(HolidaysOrderVo vo) {
        List<HolidaysOrderTravelerVo> travelers = travelerMapper.selectVoList(Wrappers.lambdaQuery(HolidaysOrderTraveler.class)
            .eq(HolidaysOrderTraveler::getOrderId, vo.getId())
            .orderByAsc(HolidaysOrderTraveler::getTravelerNo)
            .orderByAsc(HolidaysOrderTraveler::getId));
        List<HolidaysOrderExtraVo> extras = extraMapper.selectVoList(Wrappers.lambdaQuery(HolidaysOrderExtra.class)
            .eq(HolidaysOrderExtra::getOrderId, vo.getId())
            .orderByAsc(HolidaysOrderExtra::getId));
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
        vo.setChangeHistory(loadCustomerSafeChangeHistory(vo.getId()));
    }

    /** Only a fixed, purpose-written description per event type is ever shown to the customer -
     * never the raw internal {@code note}, which can include staff-only asides (#227 gap 5). Event
     * types not in this list (traveller-detail lock/unlock, balance-overdue reminders, and other
     * internal-only events) are left out of the customer's history entirely. */
    private List<CustomerSafeOrderEventVo> loadCustomerSafeChangeHistory(Long orderId) {
        List<HolidaysOrderEvent> events = eventMapper.selectList(Wrappers.lambdaQuery(HolidaysOrderEvent.class)
            .eq(HolidaysOrderEvent::getOrderId, orderId)
            .in(HolidaysOrderEvent::getEventType, List.of("TRAVELER_ADDED", "TRAVELER_REMOVED", "TRAVELER_REPLACED",
                "TRAVELER_EDITED", "DATES_ADJUSTED", "DEPARTURE_CHANGED", "ROOM_ARRANGEMENT_CHANGED",
                "AMENDMENT_PAYMENT_RECEIVED"))
            .orderByDesc(HolidaysOrderEvent::getCreateTime)
            .orderByDesc(HolidaysOrderEvent::getId));
        return events.stream()
            .map(event -> new CustomerSafeOrderEventVo(event.getEventType(),
                customerSafeDescription(event.getEventType()), event.getCreateTime()))
            .toList();
    }

    private String customerSafeDescription(String eventType) {
        return switch (eventType) {
            case "TRAVELER_ADDED" -> "A traveller was added to your booking.";
            case "TRAVELER_REMOVED" -> "A traveller was removed from your booking.";
            case "TRAVELER_REPLACED" -> "A traveller on your booking was replaced.";
            case "TRAVELER_EDITED" -> "Traveller details were updated.";
            case "DATES_ADJUSTED" -> "Your travel dates were changed.";
            case "DEPARTURE_CHANGED" -> "Your departure was changed.";
            case "ROOM_ARRANGEMENT_CHANGED" -> "Your room arrangement was updated.";
            case "AMENDMENT_PAYMENT_RECEIVED" -> "A payment for a booking change was received.";
            default -> "Your booking was updated.";
        };
    }

    private OrderListItemVo toListItemVo(HolidaysOrder order) {
        OrderListItemVo vo = new OrderListItemVo();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setTourId(order.getTourId());
        vo.setTourName(order.getTourName());
        vo.setTourCoverImage(order.getTourCoverImage());
        vo.setDepartureDate(order.getDepartureDate());
        vo.setTravelerCount(order.getTravelerCount());
        vo.setSingleRooms(order.getSingleRooms());
        vo.setRoomShare(order.getRoomShare());
        vo.setSingleSupplementAmount(order.getSingleSupplementAmount());
        vo.setCurrency(order.getCurrency());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setStatus(order.getStatus());
        vo.setPaymentPlan(order.getPaymentPlan());
        vo.setPaidAmount(order.getPaidAmount());
        vo.setBalanceAmount(order.getBalanceAmount());
        vo.setBalanceDueDate(order.getBalanceDueDate());
        vo.setAmountDue(computeAmountDue(order.getTotalAmount(), order.getPaidAmount()));
        vo.setCreateTime(order.getCreateTime());
        return vo;
    }

    /** max(total - paid, 0): never negative, e.g. after a refund brings paidAmount above the
     * post-refund total (#227 gap 6). */
    private static BigDecimal computeAmountDue(BigDecimal totalAmount, BigDecimal paidAmount) {
        BigDecimal total = totalAmount == null ? BigDecimal.ZERO : totalAmount;
        BigDecimal paid = paidAmount == null ? BigDecimal.ZERO : paidAmount;
        BigDecimal due = total.subtract(paid);
        return due.signum() > 0 ? due : BigDecimal.ZERO;
    }

    private HolidaysOrder findPendingOrderForDeparture(Long userId, Long departureId) {
        return orderMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrder.class)
            .eq(HolidaysOrder::getCustomerUserId, userId)
            .eq(HolidaysOrder::getDepartureId, departureId)
            .eq(HolidaysOrder::getStatus, ORDER_STATUS_PENDING_PAYMENT)
            .orderByDesc(HolidaysOrder::getCreateTime)
            .last("limit 1"));
    }

    /** One account should not be able to hold an unlimited number of 30-minute seat reservations
     * open at once (#152 B3). */
    private void enforcePendingOrderCap(Long userId) {
        Long pendingCount = orderMapper.selectCount(Wrappers.lambdaQuery(HolidaysOrder.class)
            .eq(HolidaysOrder::getCustomerUserId, userId)
            .eq(HolidaysOrder::getStatus, ORDER_STATUS_PENDING_PAYMENT));
        if (pendingCount != null && pendingCount >= MAX_PENDING_ORDERS_PER_CUSTOMER) {
            throw new ServiceException("You already have bookings waiting for payment. Please pay or cancel one before starting another.");
        }
    }

    // Pre-checking the DB and then inserting would leave a gap for two concurrent requests to pick
    // the same reference, so the real uniqueness guard is the retry-on-insert in insertOrderWithUniqueNo;
    // this pre-check just avoids a wasted insert attempt in the common case.
    private void insertOrderWithUniqueNo(HolidaysOrder order) {
        for (int attempt = 0; attempt < ORDER_NO_MAX_ATTEMPTS; attempt++) {
            order.setOrderNo(generateOrderNo());
            try {
                orderMapper.insert(order);
                return;
            } catch (DuplicateKeyException ignored) {
                // order_no collided with a concurrent insert; try again with a fresh one
            }
        }
        throw new ServiceException("Could not generate a unique booking reference. Please try again.");
    }

    private String generateOrderNo() {
        for (int attempt = 0; attempt < ORDER_NO_MAX_ATTEMPTS; attempt++) {
            String candidate = "BH-" + randomOrderNoSuffix();
            if (orderMapper.selectCount(Wrappers.lambdaQuery(HolidaysOrder.class)
                .eq(HolidaysOrder::getOrderNo, candidate)) == 0) {
                return candidate;
            }
        }
        throw new ServiceException("Could not generate a unique booking reference. Please try again.");
    }

    private String randomOrderNoSuffix() {
        StringBuilder suffix = new StringBuilder(ORDER_NO_LENGTH);
        for (int i = 0; i < ORDER_NO_LENGTH; i++) {
            suffix.append(ORDER_NO_ALPHABET.charAt(ORDER_NO_RANDOM.nextInt(ORDER_NO_ALPHABET.length())));
        }
        return suffix.toString();
    }

}
