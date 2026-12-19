package com.boxhilltravel.payment.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.constant.PaymentType;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.payment.config.StripeProperties;
import com.boxhilltravel.payment.constant.PaymentStatus;
import com.boxhilltravel.payment.domain.vo.PaymentCheckoutVo;
import com.boxhilltravel.payment.domain.vo.PaymentStatusVo;
import com.boxhilltravel.payment.util.MoneyMinorUnitConverter;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import com.stripe.net.RequestOptions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * Stripe Checkout and payment state service.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class StripePaymentService {

    private static final Integer ORDER_STATUS_PENDING_PAYMENT = 0;
    private static final Integer ORDER_STATUS_PAID = 1;
    private static final Integer ORDER_STATUS_CANCELLED = 4;
    private static final Integer ORDER_STATUS_REFUNDED = 5;
    /** Deposit paid, balance still owed (#136). */
    private static final Integer ORDER_STATUS_DEPOSIT_PAID = 6;

    /** Statuses on a free-booking-change amendment payment (#137) that still mean "this needs to
     * be paid" - not yet paid, and not currently mid-flight on an async payment method. A fresh
     * Checkout Session can be created for any of these (#227 gap 1); {@code PROCESSING} is
     * deliberately excluded (still possibly settling) and {@code PAID}/refund statuses are
     * terminal. */
    private static final List<String> AMENDMENT_RETRYABLE_STATUSES = List.of(
        PaymentStatus.PENDING, PaymentStatus.CHECKOUT_CREATED, PaymentStatus.PAYMENT_FAILED, PaymentStatus.EXPIRED);

    /**
     * Added on top of the real Stripe Checkout Session expiry when extending the local payment
     * deadline to match it (#152 B2): Stripe enforces its own minimum session lifetime, so the
     * local deadline must never fall before the remote session actually closes, plus enough
     * margin for webhook delivery.
     */
    private static final long PAYMENT_DEADLINE_GRACE_MINUTES = 5;

    private final StripeProperties properties;
    private final ObjectProvider<StripeClient> stripeClientProvider;
    private final StripeCurrencyResolver currencyResolver;
    private final HolidaysOrderMapper orderMapper;
    private final HolidaysOrderPaymentMapper paymentMapper;
    private final HolidaysDepartureMapper departureMapper;
    private final Clock stripeClock;

    /**
     * Creates or reuses the Checkout Session for an order.
     *
     * @param orderId order ID
     * @param userId  current user ID
     * @return Checkout Session information
     */
    @Transactional(rollbackFor = Exception.class)
    public PaymentCheckoutVo createCheckoutSession(Long orderId, Long userId) {
        HolidaysOrder order = orderMapper.selectByIdForUpdate(orderId);
        if (order == null || !userId.equals(order.getCustomerUserId())) {
            throw new ServiceException("Order not found");
        }
        validatePayable(order);
        HolidaysOrderPayment payment = getOrCreateCurrentPayment(order);
        // Only the order's original (deposit or full) payment holds its seats against a deadline;
        // a later balance payment (#136) or a free-booking-change amendment payment (#137) never
        // does - the booking is already committed, so there is nothing left to protect with a hold.
        boolean isInitialPayment = !ORDER_STATUS_DEPOSIT_PAID.equals(order.getStatus())
            && !PaymentType.AMENDMENT.equals(payment.getPaymentType());
        LocalDateTime now = LocalDateTime.now(stripeClock);
        if (isInitialPayment && order.getPaymentDeadline() == null && payment.getCheckoutExpiresAt() != null) {
            order.setPaymentDeadline(payment.getCheckoutExpiresAt());
            orderMapper.updateById(order);
            validatePayable(order);
        }
        if (payment.getCheckoutExpiresAt() != null && payment.getCheckoutExpiresAt().isAfter(now)
            && StringUtils.isNotBlank(payment.getStripeCheckoutSessionId())
            && (PaymentStatus.CHECKOUT_CREATED.equals(payment.getStatus())
            || PaymentStatus.PROCESSING.equals(payment.getStatus()))) {
            return toCheckoutVo(order, payment);
        }

        StripeClient client = requireClient();
        String currency = currencyResolver.resolve(order.getCurrency());
        validateCurrency(currency);
        long dueMinor = MoneyMinorUnitConverter.toMinor(payment.getAmount(), currency);
        if (dueMinor <= 0) {
            throw new ServiceException("Payment amount must be greater than zero");
        }

        LocalDateTime expiresAt;
        if (isInitialPayment) {
            expiresAt = order.getPaymentDeadline() != null
                ? order.getPaymentDeadline()
                : (order.getCreateTime() == null ? now : order.getCreateTime()).plusMinutes(properties.getPaymentExpireMinutes());
            if (!expiresAt.isAfter(now)) {
                throw new ServiceException("Payment deadline has expired");
            }
            if (order.getPaymentDeadline() == null) {
                order.setPaymentDeadline(expiresAt);
                orderMapper.updateById(order);
            }
        } else {
            // No hold to protect: a generous, fixed window (capped by Stripe's own 24h maximum).
            expiresAt = now.plusHours(24);
        }

        SessionCreateParams.Builder builder = SessionCreateParams.builder()
            .setUiMode(SessionCreateParams.UiMode.HOSTED_PAGE)
            .setMode(SessionCreateParams.Mode.PAYMENT)
            .setBillingAddressCollection(SessionCreateParams.BillingAddressCollection.AUTO)
            .setPhoneNumberCollection(SessionCreateParams.PhoneNumberCollection.builder()
                .setEnabled(true)
                .build())
            .setAutomaticTax(SessionCreateParams.AutomaticTax.builder()
                .setEnabled(false)
                .build())
            .setAllowPromotionCodes(false)
            .setSubmitType(SessionCreateParams.SubmitType.AUTO)
            // Card only: delayed-notification methods (bank debits, etc.) would otherwise let a
            // payment settle well after our 30-minute hold and the seats it protects (#152 B2b).
            .addAllowedPaymentMethodType(SessionCreateParams.AllowedPaymentMethodType.CARD)
            .setIntegrationIdentifier("hosted_web_0002")
            .setOriginContext(SessionCreateParams.OriginContext.WEB)
            .setSuccessUrl(buildRedirectUrl(properties.getSuccessUrl(), order, false))
            .setCancelUrl(buildRedirectUrl(properties.getCancelUrl(), order, true))
            .setExpiresAt(checkoutExpiration(expiresAt))
            // Lets the Stripe dashboard be searched/reconciled by order without opening the admin
            // app, and shows the traveller's own reference on their bank/card statement (#152 B9).
            .setClientReferenceId(order.getOrderNo())
            .setPaymentIntentData(SessionCreateParams.PaymentIntentData.builder()
                .putMetadata("orderId", String.valueOf(orderId))
                .setDescription(StringUtils.isNotBlank(order.getOrderNo())
                    ? "BoxHillTravel order " + order.getOrderNo() : "BoxHillTravel order " + orderId)
                .build())
            .putMetadata("orderId", String.valueOf(orderId))
            .putMetadata("paymentId", String.valueOf(payment.getId()));
        String customerEmail = StringUtils.isNotBlank(order.getContactEmail()) ? order.getContactEmail() : order.getCustomerEmail();
        if (StringUtils.isNotBlank(customerEmail)) {
            builder.setCustomerEmail(customerEmail);
        }

        if (PaymentType.DEPOSIT.equals(payment.getPaymentType())) {
            addLineItem(builder, "Deposit - " + order.getTourName(), payment.getAmount(), currency);
        } else if (PaymentType.BALANCE.equals(payment.getPaymentType())) {
            addLineItem(builder, "Balance - " + order.getTourName(), payment.getAmount(), currency);
        } else if (PaymentType.AMENDMENT.equals(payment.getPaymentType())) {
            addLineItem(builder, "Booking change - " + order.getTourName(), payment.getAmount(), currency);
        } else {
            addLineItem(builder, order.getTourName(), order.getTourAmount(), currency);
            addLineItem(builder, singleSupplementLineName(order), order.getSingleSupplementAmount(), currency);
            if (order.getExtrasAmount() != null && order.getExtrasAmount().signum() > 0) {
                addLineItem(builder, "Travel extras", order.getExtrasAmount(), currency);
            }
        }

        try {
            Session session = client.v1().checkout().sessions().create(builder.build(),
                RequestOptions.builder().setIdempotencyKey("checkout:" + payment.getId()).build());
            if (StringUtils.isBlank(session.getUrl())) {
                throw new ServiceException("Stripe did not return a Checkout URL");
            }
            payment.setPaymentMethod("STRIPE_CHECKOUT");
            payment.setStatus(PaymentStatus.CHECKOUT_CREATED);
            payment.setStripeCheckoutSessionId(session.getId());
            payment.setStripePaymentIntentId(session.getPaymentIntent());
            payment.setAmountMinor(dueMinor);
            LocalDateTime checkoutExpiresAt = session.getExpiresAt() == null ? expiresAt
                : LocalDateTime.ofInstant(Instant.ofEpochSecond(session.getExpiresAt()), stripeClock.getZone());
            payment.setCheckoutExpiresAt(checkoutExpiresAt);
            payment.setFailureCode(null);
            payment.setCheckoutUrl(session.getUrl());
            paymentMapper.updateById(payment);
            if (isInitialPayment) {
                // Stripe enforces its own minimum session lifetime (at least 30 minutes from
                // creation), which can run past our local deadline, especially when "Pay" is
                // clicked late in the window. Extend the local deadline to match so the recovery
                // scheduler never cancels an order while its Stripe session can still be paid
                // (#152 B2a).
                LocalDateTime requiredDeadline = checkoutExpiresAt.plusMinutes(PAYMENT_DEADLINE_GRACE_MINUTES);
                if (requiredDeadline.isAfter(order.getPaymentDeadline())) {
                    order.setPaymentDeadline(requiredDeadline);
                    orderMapper.updateById(order);
                }
            }
            return toCheckoutVo(order, payment);
        } catch (StripeException ex) {
            log.error("Stripe Checkout Session creation failed, orderNo={}", order.getOrderNo(), ex);
            throw new ServiceException("Unable to create Stripe Checkout Session");
        }
    }

    /**
     * Queries payment state for a customer order. Reports on whichever payment is currently
     * relevant - an outstanding free-booking-change amendment first, else the latest payment row
     * - rather than always the latest row by id, which used to under-report an amendment's own
     * status once something else became the most recently created payment (#227 gap 4).
     */
    public PaymentStatusVo queryPaymentStatus(Long orderId, Long userId) {
        HolidaysOrder order = getUserOrder(orderId, userId);
        HolidaysOrderPayment payment = getCurrentRelevantPayment(order);
        PaymentStatusVo vo = new PaymentStatusVo();
        vo.setOrderId(order.getId());
        vo.setOrderStatus(order.getStatus());
        vo.setPaymentStatus(payment.getStatus());
        vo.setPaidAmount(order.getPaidAmount());
        vo.setRefundedAmount(order.getRefundedAmount() == null ? BigDecimal.ZERO : order.getRefundedAmount());
        vo.setCurrency(currencyResolver.resolve(order.getCurrency()));
        vo.setPaymentDeadline(order.getPaymentDeadline());
        vo.setPaymentType(payment.getPaymentType());
        vo.setPaymentId(payment.getId());
        vo.setStripeCheckoutSessionId(payment.getStripeCheckoutSessionId());
        return vo;
    }

    /**
     * Read-only counterpart to {@link #getOrCreateCurrentPayment}: the same "an outstanding
     * amendment first" preference, but never creates a balance row as a side effect of a status
     * check, and also treats a {@code PROCESSING} amendment as current (still worth reporting on,
     * even though it isn't offered a fresh Checkout Session while in flight).
     */
    private HolidaysOrderPayment getCurrentRelevantPayment(HolidaysOrder order) {
        HolidaysOrderPayment amendment = paymentMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
            .eq(HolidaysOrderPayment::getOrderId, order.getId())
            .eq(HolidaysOrderPayment::getPaymentType, PaymentType.AMENDMENT)
            .in(HolidaysOrderPayment::getStatus, PaymentStatus.PENDING, PaymentStatus.CHECKOUT_CREATED,
                PaymentStatus.PAYMENT_FAILED, PaymentStatus.EXPIRED, PaymentStatus.PROCESSING)
            .orderByDesc(HolidaysOrderPayment::getId)
            .last("limit 1"));
        return amendment != null ? amendment : getPayment(order.getId());
    }

    /**
     * Expires one pending order and releases its reserved seats.
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean expireOrder(Long orderId) {
        HolidaysOrder order = orderMapper.selectByIdForUpdate(orderId);
        if (order == null || !ORDER_STATUS_PENDING_PAYMENT.equals(order.getStatus())) return false;
        if (order.getPaymentDeadline() == null && order.getCreateTime() != null) {
            order.setPaymentDeadline(order.getCreateTime().plusMinutes(properties.getPaymentExpireMinutes()));
            orderMapper.updateById(order);
        }
        if (order.getPaymentDeadline() == null || order.getPaymentDeadline().isAfter(LocalDateTime.now(stripeClock))) {
            return false;
        }
        int updated = orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
            .set(HolidaysOrder::getStatus, ORDER_STATUS_CANCELLED)
            .eq(HolidaysOrder::getId, orderId)
            .eq(HolidaysOrder::getStatus, ORDER_STATUS_PENDING_PAYMENT));
        if (updated == 0) {
            return false;
        }
        paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
            .set(HolidaysOrderPayment::getStatus, PaymentStatus.EXPIRED)
            .eq(HolidaysOrderPayment::getOrderId, orderId)
            .in(HolidaysOrderPayment::getStatus, PaymentStatus.PENDING, PaymentStatus.CHECKOUT_CREATED,
                PaymentStatus.PROCESSING));
        releaseSeats(order);
        return true;
    }

    /**
     * Expires one free-booking-change amendment payment's Checkout Session (#227 gap 3), without
     * touching the order's own status or seats - unlike {@link #expireOrder}, an amendment never
     * holds a seat reservation and the order it belongs to is already paid/confirmed. Only moves a
     * row still in flight ({@code CHECKOUT_CREATED}/{@code PROCESSING}); a no-op for anything
     * already resolved, so a stale webhook for a session already superseded by a retry (which
     * overwrites this same row's session id) cannot undo that retry.
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean expireAmendmentPayment(Long paymentId) {
        return paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
            .set(HolidaysOrderPayment::getStatus, PaymentStatus.EXPIRED)
            .eq(HolidaysOrderPayment::getId, paymentId)
            .eq(HolidaysOrderPayment::getPaymentType, PaymentType.AMENDMENT)
            .in(HolidaysOrderPayment::getStatus, PaymentStatus.CHECKOUT_CREATED, PaymentStatus.PROCESSING)) > 0;
    }

    /** Returns expired local sessions whose remote closure still needs to be confirmed. */
    public List<Long> findSessionsToExpire() {
        return paymentMapper.selectList(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
                .eq(HolidaysOrderPayment::getStatus, PaymentStatus.EXPIRED)
                .isNotNull(HolidaysOrderPayment::getStripeCheckoutSessionId)
                .isNotNull(HolidaysOrderPayment::getCheckoutUrl)
                .orderByAsc(HolidaysOrderPayment::getUpdateTime).last("limit 50"))
            .stream().map(HolidaysOrderPayment::getId).toList();
    }

    /**
     * Closes an expired reservation's Stripe session. A failed request leaves the URL in place
     * so the recovery job can retry; expired sessions are never offered by the pay endpoint.
     */
    public void closeExpiredSession(Long paymentId) {
        HolidaysOrderPayment payment = paymentMapper.selectById(paymentId);
        if (payment == null || !PaymentStatus.EXPIRED.equals(payment.getStatus())
            || StringUtils.isBlank(payment.getCheckoutUrl()) || StringUtils.isBlank(payment.getStripeCheckoutSessionId())) {
            return;
        }
        try {
            StripeClient client = requireClient();
            Session session = client.v1().checkout().sessions().retrieve(payment.getStripeCheckoutSessionId());
            if ("open".equals(session.getStatus())) {
                session = client.v1().checkout().sessions().expire(payment.getStripeCheckoutSessionId());
            }
            if ("expired".equals(session.getStatus()) || "complete".equals(session.getStatus())) {
                paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
                    .set(HolidaysOrderPayment::getCheckoutUrl, null)
                    .eq(HolidaysOrderPayment::getId, paymentId)
                    .eq(HolidaysOrderPayment::getStripeCheckoutSessionId, payment.getStripeCheckoutSessionId()));
            }
        } catch (StripeException ex) {
            paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
                .set(HolidaysOrderPayment::getUpdateTime, LocalDateTime.now(stripeClock))
                .eq(HolidaysOrderPayment::getId, paymentId));
            log.warn("Stripe session closure will be retried, sessionId={}", payment.getStripeCheckoutSessionId());
        }
    }

    private long checkoutExpiration(LocalDateTime deadline) {
        long now = stripeClock.instant().getEpochSecond();
        long localDeadline = deadline.atZone(stripeClock.getZone()).toEpochSecond();
        // Stripe requires at least 30 minutes from session creation; leave a minute for transit.
        // When this pushes the session's real expiry past the local deadline, the caller extends
        // the local deadline to match (#152 B2a) rather than cancelling a session Stripe still
        // considers payable.
        return Math.min(now + 24 * 60 * 60, Math.max(localDeadline, now + 31 * 60));
    }

    /**
     * Stripe line item label for the single supplement, e.g. "Single room supplement × 2".
     */
    static String singleSupplementLineName(HolidaysOrder order) {
        int rooms = order.getSingleRooms() == null ? 0 : order.getSingleRooms();
        return "Single room supplement \u00d7 " + rooms;
    }

    private void addLineItem(SessionCreateParams.Builder builder, String name, BigDecimal amount, String currency) {
        if (amount == null || amount.signum() <= 0) {
            return;
        }
        long minor = MoneyMinorUnitConverter.toMinor(amount, currency);
        builder.addLineItem(SessionCreateParams.LineItem.builder()
            .setQuantity(1L)
            .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                .setCurrency(currency)
                .setUnitAmount(minor)
                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                    .setName(StringUtils.defaultIfBlank(name, "Travel booking"))
                    .build())
                .build())
            .build());
    }

    private HolidaysOrder getUserOrder(Long orderId, Long userId) {
        HolidaysOrder order = orderMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, orderId)
            .eq(HolidaysOrder::getCustomerUserId, userId));
        if (order == null) {
            throw new ServiceException("Order not found");
        }
        return order;
    }

    private HolidaysOrderPayment getPayment(Long orderId) {
        HolidaysOrderPayment payment = paymentMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
            .eq(HolidaysOrderPayment::getOrderId, orderId)
            .orderByDesc(HolidaysOrderPayment::getId)
            .last("limit 1"));
        if (payment == null) {
            throw new ServiceException("Payment record not found");
        }
        return payment;
    }

    private void validatePayable(HolidaysOrder order) {
        if (ORDER_STATUS_CANCELLED.equals(order.getStatus()) || ORDER_STATUS_REFUNDED.equals(order.getStatus())) {
            throw new ServiceException("This order cannot be paid");
        }
        if (hasOutstandingAmendment(order.getId())) {
            // A free-booking-change amendment (#137) is payable whatever the order's own status
            // is (it's already paid/confirmed) - only a cancelled/refunded order, excluded above,
            // has nothing left to collect. Includes a previously-failed or expired amendment
            // attempt, not just a never-tried one (#227 gap 1).
            return;
        }
        if (ORDER_STATUS_DEPOSIT_PAID.equals(order.getStatus())) {
            // No hold, no deadline: the balance can be paid at any time before departure.
            return;
        }
        if (!ORDER_STATUS_PENDING_PAYMENT.equals(order.getStatus())) {
            if (ORDER_STATUS_PAID.equals(order.getStatus())) {
                throw new ServiceException("Order has already been paid");
            }
            throw new ServiceException("Only pending payment orders can be paid");
        }
        if (order.getPaymentDeadline() != null && !order.getPaymentDeadline().isAfter(LocalDateTime.now(stripeClock))) {
            throw new ServiceException("Payment deadline has expired");
        }
    }

    private boolean hasOutstandingAmendment(Long orderId) {
        return paymentMapper.exists(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
            .eq(HolidaysOrderPayment::getOrderId, orderId)
            .eq(HolidaysOrderPayment::getPaymentType, PaymentType.AMENDMENT)
            .in(HolidaysOrderPayment::getStatus, AMENDMENT_RETRYABLE_STATUSES));
    }

    /**
     * Returns the payment that's currently due: an outstanding free-booking-change amendment
     * (#137) first if there is one - including one stuck in {@code CHECKOUT_CREATED} from an
     * earlier attempt, not paid, not currently payable with a different (BALANCE) session even on
     * a deposit-paid order (#227 gaps 1-2) - else the order's original (deposit or full) payment
     * while pending, or its balance payment once the deposit has been paid - creating that
     * balance row the first time it's needed (#136).
     * <p>
     * #230 asked whether this amendment-before-balance ordering (and the website hiding "Pay
     * balance" while a change difference is unpaid) is a gap. It's intentional: an order with a
     * pending price change shouldn't let the customer pay off the old balance while that change is
     * still in flight, since the change could itself affect what's owed. Left as-is.
     */
    private HolidaysOrderPayment getOrCreateCurrentPayment(HolidaysOrder order) {
        HolidaysOrderPayment outstandingAmendment = paymentMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
            .eq(HolidaysOrderPayment::getOrderId, order.getId())
            .eq(HolidaysOrderPayment::getPaymentType, PaymentType.AMENDMENT)
            .in(HolidaysOrderPayment::getStatus, AMENDMENT_RETRYABLE_STATUSES)
            .orderByDesc(HolidaysOrderPayment::getId)
            .last("limit 1"));
        if (outstandingAmendment != null) {
            return outstandingAmendment;
        }
        if (!ORDER_STATUS_DEPOSIT_PAID.equals(order.getStatus())) {
            return getPayment(order.getId());
        }
        HolidaysOrderPayment balance = paymentMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
            .eq(HolidaysOrderPayment::getOrderId, order.getId())
            .eq(HolidaysOrderPayment::getPaymentType, PaymentType.BALANCE)
            .orderByDesc(HolidaysOrderPayment::getId)
            .last("limit 1"));
        if (balance != null) {
            return balance;
        }
        HolidaysOrderPayment created = new HolidaysOrderPayment();
        created.setOrderId(order.getId());
        created.setPaymentNo("PAY" + order.getOrderNo() + "-BAL");
        created.setPaymentMethod("STRIPE_CHECKOUT");
        created.setPaymentType(PaymentType.BALANCE);
        created.setAmount(order.getBalanceAmount());
        created.setCurrency(order.getCurrency());
        created.setStatus(PaymentStatus.PENDING);
        paymentMapper.insert(created);
        return created;
    }

    private void validateCurrency(String currency) {
        if (properties.getSupportedCurrencies() == null || properties.getSupportedCurrencies().isEmpty()) {
            return;
        }
        boolean allowed = properties.getSupportedCurrencies().stream()
            .map(item -> item.toLowerCase(Locale.ROOT))
            .anyMatch(currency::equals);
        if (!allowed) {
            throw new ServiceException("Payment currency is not enabled: " + currency);
        }
    }

    private StripeClient requireClient() {
        if (!properties.isEnabled()) {
            throw new ServiceException("Stripe payment is not enabled");
        }
        StripeClient client = stripeClientProvider.getIfAvailable();
        if (client == null) {
            throw new ServiceException("Stripe payment is not configured");
        }
        return client;
    }

    private String buildRedirectUrl(String baseUrl, HolidaysOrder order, boolean cancelled) {
        if (StringUtils.isBlank(baseUrl)) {
            throw new ServiceException("Stripe redirect URL is not configured");
        }
        String separator = baseUrl.contains("?") ? "&" : "?";
        return baseUrl + separator + "orderId=" + order.getId() + "&session_id={CHECKOUT_SESSION_ID}"
            + (cancelled ? "&cancelled=1" : "");
    }

    private PaymentCheckoutVo toCheckoutVo(HolidaysOrder order, HolidaysOrderPayment payment) {
        PaymentCheckoutVo vo = new PaymentCheckoutVo();
        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setSessionId(payment.getStripeCheckoutSessionId());
        vo.setCheckoutUrl(payment.getCheckoutUrl());
        vo.setCurrency(currencyResolver.resolve(order.getCurrency()));
        vo.setAmount(payment.getAmount());
        vo.setPaymentStatus(payment.getStatus());
        // Only the original (deposit or full) payment has a seat-hold deadline on the order
        // itself; a balance payment (DEPOSIT_PAID status) or an amendment payment's own checkout
        // expiry is the only one that means anything for it.
        boolean usesOrderDeadline = !ORDER_STATUS_DEPOSIT_PAID.equals(order.getStatus()) && !PaymentType.AMENDMENT.equals(payment.getPaymentType());
        vo.setExpiresAt(usesOrderDeadline && order.getPaymentDeadline() != null ? order.getPaymentDeadline() : payment.getCheckoutExpiresAt());
        return vo;
    }

    /**
     * Credits this order's travellers back to its departure. Safe to call exactly once per
     * order: every caller must guard against calling it twice for the same order (e.g. by
     * checking that the status change which made the seats releasable actually happened).
     */
    public void releaseSeats(HolidaysOrder order) {
        if (order.getDepartureId() == null || order.getTravelerCount() == null || order.getTravelerCount() <= 0) {
            return;
        }
        // Only reopen a "Full" departure when it became full automatically (available_count hit
        // 0). A departure staff closed by hand while seats remained must stay closed; evaluating
        // this SET clause first means it still sees the pre-release available_count (#152 B1).
        departureMapper.update(null, Wrappers.lambdaUpdate(HolidaysDeparture.class)
            .setSql("status = CASE WHEN status = 2 AND COALESCE(available_count, 0) = 0 THEN 1 ELSE status END")
            .setSql("booked_count = GREATEST(COALESCE(booked_count, 0) - {0}, 0)", order.getTravelerCount())
            .setSql("available_count = COALESCE(available_count, 0) + {0}", order.getTravelerCount())
            .eq(HolidaysDeparture::getId, order.getDepartureId())
            .in(HolidaysDeparture::getStatus, 1, 2));
    }

    /**
     * Atomically reserves this order's seats again, e.g. when a Stripe payment succeeds for an
     * order whose reservation was already released as expired (#152 B2). Mirrors
     * {@code CustomerOrderServiceImpl.reserveDepartureSeats}: only reserves from an open (status
     * 1) departure with enough available seats, and auto-closes it when that empties it.
     */
    public boolean reserveSeatsIfAvailable(HolidaysOrder order) {
        if (order.getDepartureId() == null || order.getTravelerCount() == null || order.getTravelerCount() <= 0) {
            return true;
        }
        int updated = departureMapper.update(null, Wrappers.lambdaUpdate(HolidaysDeparture.class)
            .setSql("booked_count = COALESCE(booked_count, 0) + {0}", order.getTravelerCount())
            .setSql("available_count = available_count - {0}", order.getTravelerCount())
            .eq(HolidaysDeparture::getId, order.getDepartureId())
            .eq(HolidaysDeparture::getStatus, 1)
            .isNotNull(HolidaysDeparture::getAvailableCount)
            .ge(HolidaysDeparture::getAvailableCount, order.getTravelerCount()));
        if (updated == 0) {
            return false;
        }
        departureMapper.update(null, Wrappers.lambdaUpdate(HolidaysDeparture.class)
            .set(HolidaysDeparture::getStatus, 2)
            .eq(HolidaysDeparture::getId, order.getDepartureId())
            .eq(HolidaysDeparture::getStatus, 1)
            .eq(HolidaysDeparture::getAvailableCount, 0));
        return true;
    }

}
