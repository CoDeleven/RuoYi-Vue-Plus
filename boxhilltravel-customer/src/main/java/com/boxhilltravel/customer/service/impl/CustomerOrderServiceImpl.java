package com.boxhilltravel.customer.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.boxhilltravel.core.constant.ContactPreferenceConstants;
import com.boxhilltravel.core.constant.OrderStatus;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderDocument;
import com.boxhilltravel.core.domain.HolidaysOrderExtra;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.domain.HolidaysOrderTraveler;
import com.boxhilltravel.core.domain.cancellation.CancellationPolicy;
import com.boxhilltravel.core.domain.vo.HolidaysOrderDocumentVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderExtraVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderPaymentVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderRefundVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderTravelerVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderDocumentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderExtraMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderRefundMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderTravelerMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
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
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.json.utils.JsonUtils;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.satoken.utils.LoginHelper;
import org.dromara.system.domain.vo.SysUserVo;
import org.dromara.system.service.ISysUserService;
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
    private final HolidaysOrderExtraMapper extraMapper;
    private final HolidaysOrderPaymentMapper paymentMapper;
    private final HolidaysOrderRefundMapper refundMapper;
    private final HolidaysOrderDocumentMapper documentMapper;
    private final HolidaysDepartureMapper departureMapper;
    private final StripePaymentService stripePaymentService;
    private final StripeProperties stripeProperties;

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
        order.setPolicyCode(CancellationPolicy.current().code());
        insertOrderWithUniqueNo(order);

        insertTravelers(order.getId(), bo.getTravelers());
        insertExtras(order.getId(), bo.getTravelExtras(), quote.departure().getDepartureDate(), quote.departure().getReturnDate());
        insertPayment(order);
        return queryById(order.getId());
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
        return true;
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
        HolidaysOrderPayment payment = new HolidaysOrderPayment();
        payment.setOrderId(order.getId());
        payment.setPaymentNo("PAY" + order.getOrderNo());
        payment.setPaymentMethod("STRIPE_CHECKOUT");
        payment.setAmount(order.getTotalAmount());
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
        vo.setCreateTime(order.getCreateTime());
        return vo;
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
