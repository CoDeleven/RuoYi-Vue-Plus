package com.boxhilltravel.payment.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.boxhilltravel.core.constant.PaymentType;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.domain.StripeWebhookEvent;
import com.boxhilltravel.core.domain.bo.StripeWebhookEventBo;
import com.boxhilltravel.core.domain.vo.StripeWebhookEventVo;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.StripeWebhookEventMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;
import com.boxhilltravel.payment.config.StripeProperties;
import com.boxhilltravel.payment.constant.PaymentStatus;
import com.boxhilltravel.payment.constant.WebhookStatus;
import com.boxhilltravel.core.service.TeamNotificationService;
import com.boxhilltravel.payment.event.OrderPaidEvent;
import com.boxhilltravel.payment.util.MoneyMinorUnitConverter;
import org.springframework.web.util.HtmlUtils;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.net.Webhook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.json.utils.JsonUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Stripe webhook verification and asynchronous processing.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class StripeWebhookService {

    private final StripeProperties properties;
    private final ObjectProvider<StripeWebhookService> selfProvider;
    private final StripePaymentService paymentService;
    private final StripeCurrencyResolver currencyResolver;
    private final StripeRefundService refundService;
    private final StripeWebhookEventMapper eventMapper;
    private final HolidaysOrderMapper orderMapper;
    private final HolidaysOrderPaymentMapper paymentMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock stripeClock;
    private final TeamNotificationService teamNotificationService;
    private final OrderEventRecorder eventRecorder;

    /** After this many failed attempts, an event stops retrying and the team is emailed (#152 B8). */
    private static final int MAX_WEBHOOK_ATTEMPTS = 10;

    /**
     * Verifies and accepts a Stripe webhook payload.
     */
    public void accept(String payload, String signature) {
        if (StringUtils.isBlank(properties.getWebhookSecret())) {
            throw new ServiceException("Stripe webhook secret is not configured");
        }
        Event event;
        try {
            event = Webhook.constructEvent(payload, signature, properties.getWebhookSecret());
        } catch (SignatureVerificationException | IllegalArgumentException ex) {
            throw new ServiceException("Invalid Stripe webhook signature");
        }
        StripeWebhookEvent existing = eventMapper.selectOne(Wrappers.lambdaQuery(StripeWebhookEvent.class)
            .eq(StripeWebhookEvent::getEventId, event.getId()));
        if (existing != null) {
            return;
        }
        StripeWebhookEvent record = new StripeWebhookEvent();
        record.setEventId(event.getId());
        record.setEventType(event.getType());
        String rawObject = event.getDataObjectDeserializer().getRawJson();
        Map<String, Object> rawObjectMap = JsonUtils.parseObject(rawObject, Map.class);
        record.setObjectId(rawObjectMap == null ? null : String.valueOf(rawObjectMap.get("id")));
        record.setPayload(payload);
        record.setProcessStatus(WebhookStatus.PENDING);
        record.setReceivedAt(LocalDateTime.now(stripeClock));
        try {
            eventMapper.insert(record);
        } catch (Exception ex) {
            // A concurrent delivery can win the unique event_id insert.
            if (eventMapper.selectOne(Wrappers.lambdaQuery(StripeWebhookEvent.class)
                .eq(StripeWebhookEvent::getEventId, event.getId())) == null) {
                throw ex;
            }
            return;
        }
        selfProvider.getObject().processAsync(record.getId());
    }

    /**
     * Processes a previously accepted event.
     */
    @Async
    public void processAsync(Long recordId) {
        processAcceptedEvent(recordId);
    }

    /** Runs the inbox transaction before dispatching any remote refund request. */
    public void processAcceptedEvent(Long recordId) {
        Long refundId;
        try {
            refundId = selfProvider.getObject().processEvent(recordId);
        } catch (Exception ex) {
            log.error("Stripe webhook processing failed, recordId={}", recordId, ex);
            StripeWebhookEvent current = eventMapper.selectById(recordId);
            int attempts = (current == null || current.getAttempts() == null ? 0 : current.getAttempts()) + 1;
            // Stops retrying a permanently-broken event forever and alerts the team instead of
            // silently hammering it every recovery scan (#152 B8).
            boolean dead = attempts >= MAX_WEBHOOK_ATTEMPTS;
            eventMapper.update(null, Wrappers.lambdaUpdate(StripeWebhookEvent.class)
                .set(StripeWebhookEvent::getProcessStatus, dead ? WebhookStatus.DEAD : WebhookStatus.FAILED)
                .set(StripeWebhookEvent::getAttempts, attempts)
                .set(StripeWebhookEvent::getProcessedAt, LocalDateTime.now(stripeClock))
                .set(StripeWebhookEvent::getErrorMessage, StringUtils.substring(ex.getMessage(), 0, 1000))
                .eq(StripeWebhookEvent::getId, recordId)
                .ne(StripeWebhookEvent::getProcessStatus, WebhookStatus.SUCCEEDED));
            if (dead && current != null) {
                teamNotificationService.notifyTeam(
                    "Stripe webhook event gave up after " + attempts + " attempts: " + current.getEventType(),
                    "<p>Event <strong>" + HtmlUtils.htmlEscape(StringUtils.defaultString(current.getEventId())) + "</strong> ("
                        + HtmlUtils.htmlEscape(StringUtils.defaultString(current.getEventType())) + ") failed " + attempts
                        + " times and will no longer be retried automatically.</p><p>Last error: "
                        + HtmlUtils.htmlEscape(StringUtils.substring(ex.getMessage(), 0, 1000)) + "</p>", null);
            }
            return;
        }
        if (refundId != null) {
            try {
                refundService.submitRefund(refundId);
            } catch (Exception ex) {
                log.error("Persisted Stripe refund will be retried, refundId={}", refundId, ex);
            }
        }
    }

    /**
     * Processes domain changes and the inbox acknowledgement atomically. The public method
     * is invoked through the Spring proxy; private transactional handlers do not start transactions.
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Long processEvent(Long recordId) {
        StripeWebhookEvent record = eventMapper.selectOne(Wrappers.lambdaQuery(StripeWebhookEvent.class)
            .eq(StripeWebhookEvent::getId, recordId).last("FOR UPDATE"));
        if (record == null || WebhookStatus.SUCCEEDED.equals(record.getProcessStatus())) return null;
        Map<String, Object> root = JsonUtils.parseObject(record.getPayload(), Map.class);
        Map<String, Object> data = asMap(root.get("data"));
        Map<String, Object> object = asMap(data.get("object"));
        Long refundId = null;
        switch (record.getEventType()) {
            case "checkout.session.completed", "checkout.session.async_payment_succeeded" ->
                refundId = markPaid(object);
            case "checkout.session.async_payment_failed", "payment_intent.payment_failed" ->
                markFailed(object);
            case "checkout.session.expired" -> expire(object);
            case "refund.updated" -> updateRefund(object);
            case "charge.refunded" -> updateChargeRefund(object);
            default -> log.debug("Ignoring unsupported Stripe event type={}", record.getEventType());
        }
        eventMapper.update(null, Wrappers.lambdaUpdate(StripeWebhookEvent.class)
            .set(StripeWebhookEvent::getProcessStatus, WebhookStatus.SUCCEEDED)
            .set(StripeWebhookEvent::getProcessedAt, LocalDateTime.now(stripeClock))
            .set(StripeWebhookEvent::getErrorMessage, null).eq(StripeWebhookEvent::getId, recordId));
        return refundId;
    }

    /** Returns failed or unfinished inbox entries, including deliveries accepted before a restart. */
    public List<Long> findEventsToRetry() {
        return eventMapper.selectList(Wrappers.lambdaQuery(StripeWebhookEvent.class)
                .in(StripeWebhookEvent::getProcessStatus, WebhookStatus.PENDING, WebhookStatus.FAILED, WebhookStatus.PROCESSING)
                .orderByAsc(StripeWebhookEvent::getProcessedAt).last("limit 50"))
            .stream().map(StripeWebhookEvent::getId).toList();
    }

    /** The admin webhook inbox screen (#238 B8): lists events, DEAD ones included, so staff can
     * see what the automatic recovery scan has given up on. */
    public PageResult<StripeWebhookEventVo> queryPageList(StripeWebhookEventBo bo, PageQuery pageQuery) {
        StripeWebhookEventBo query = bo == null ? new StripeWebhookEventBo() : bo;
        LambdaQueryWrapper<StripeWebhookEvent> wrapper = Wrappers.lambdaQuery(StripeWebhookEvent.class)
            .eq(StringUtils.isNotBlank(query.getProcessStatus()), StripeWebhookEvent::getProcessStatus, query.getProcessStatus())
            .eq(StringUtils.isNotBlank(query.getEventType()), StripeWebhookEvent::getEventType, query.getEventType())
            .eq(StringUtils.isNotBlank(query.getEventId()), StripeWebhookEvent::getEventId, query.getEventId())
            .orderByDesc(StripeWebhookEvent::getReceivedAt);
        Page<StripeWebhookEventVo> page = eventMapper.selectVoPage(pageQuery.build(), wrapper);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /** Staff retry for a webhook event the automatic recovery scan has given up on, or one still
     * mid-failure (#238 B8). Resets attempts so it gets the usual {@link #MAX_WEBHOOK_ATTEMPTS}
     * fresh tries rather than immediately going DEAD again on its next failure. */
    public void retry(Long id) {
        StripeWebhookEvent event = eventMapper.selectById(id);
        if (event == null) {
            throw new ServiceException("Webhook event not found");
        }
        if (WebhookStatus.SUCCEEDED.equals(event.getProcessStatus())) {
            throw new ServiceException("This event already succeeded");
        }
        eventMapper.update(null, Wrappers.lambdaUpdate(StripeWebhookEvent.class)
            .set(StripeWebhookEvent::getProcessStatus, WebhookStatus.PENDING)
            .set(StripeWebhookEvent::getAttempts, 0)
            .eq(StripeWebhookEvent::getId, id));
        selfProvider.getObject().processAsync(id);
    }

    private Long markPaid(Map<String, Object> object) {
        Long orderId = metadataOrderId(object);
        HolidaysOrderPayment payment = paymentForWebhookObject(object);
        if (orderId == null && payment != null) {
            orderId = payment.getOrderId();
        }
        if (orderId == null) {
            throw new ServiceException("Stripe Checkout Session is not linked to a local order");
        }
        HolidaysOrder order = orderMapper.selectByIdForUpdate(orderId);
        if (payment == null) payment = paymentForOrder(orderId);
        else payment = paymentMapper.selectById(payment.getId());
        if (order == null || payment == null) {
            throw new ServiceException("Stripe payment record is not linked to a local order");
        }
        if (!orderId.equals(payment.getOrderId())) {
            throw new ServiceException("Stripe payment is linked to a different order");
        }
        if (!"paid".equals(string(object.get("payment_status")))) {
            // Checkout can complete before an asynchronous payment method collects funds.
            if (payment.getPaidTime() == null) {
                paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
                    .set(HolidaysOrderPayment::getStatus, PaymentStatus.PROCESSING)
                    .eq(HolidaysOrderPayment::getId, payment.getId())
                    .in(HolidaysOrderPayment::getStatus, PaymentStatus.PENDING, PaymentStatus.CHECKOUT_CREATED));
            }
            return null;
        }
        String currency = MoneyMinorUnitConverter.normalizeCurrency(String.valueOf(object.get("currency")));
        String orderCurrency = currencyResolver.resolve(order.getCurrency());
        long amountMinor = number(object.get("amount_total"));
        // Compared against what this specific payment row is for (the deposit, the balance, or
        // the full amount), not always the order total (#136).
        long expectedMinor = MoneyMinorUnitConverter.toMinor(payment.getAmount(), orderCurrency);
        if (amountMinor != expectedMinor || !currency.equalsIgnoreCase(orderCurrency)) {
            throw new ServiceException("Stripe payment amount or currency does not match order");
        }
        String paymentIntent = string(object.get("payment_intent"));
        if (StringUtils.isBlank(paymentIntent)) throw new ServiceException("Stripe payment intent is missing");
        if (Integer.valueOf(5).equals(order.getStatus())) return null;
        if (PaymentStatus.PAID.equals(payment.getStatus()) || payment.getPaidTime() != null) {
            // Duplicate or out-of-order success event for a payment already recorded as paid.
            return Integer.valueOf(4).equals(order.getStatus()) ? refundService.enqueueLatePaymentRefund(orderId) : null;
        }
        if (PaymentType.BALANCE.equals(payment.getPaymentType())) {
            // The balance has no hold/deadline: it only ever moves a DEPOSIT_PAID order to PAID.
            if (!Integer.valueOf(6).equals(order.getStatus())) return null;
            orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
                .set(HolidaysOrder::getStatus, 1)
                .set(HolidaysOrder::getPaidAmount, order.getTotalAmount())
                .eq(HolidaysOrder::getId, orderId)
                .eq(HolidaysOrder::getStatus, 6));
            paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
                .set(HolidaysOrderPayment::getStatus, PaymentStatus.PAID)
                .set(HolidaysOrderPayment::getStripeCheckoutSessionId, string(object.get("id")))
                .set(HolidaysOrderPayment::getStripePaymentIntentId, paymentIntent)
                .set(HolidaysOrderPayment::getPaidTime, LocalDateTime.now(stripeClock))
                .eq(HolidaysOrderPayment::getId, payment.getId()));
            return null;
        }
        if (PaymentType.AMENDMENT.equals(payment.getPaymentType())) {
            // A free-booking-change extra payment (#137): never changes the order's status or
            // seat hold, and can land on top of any paid/confirmed/deposit-paid order, so it just
            // adds to what's already been paid.
            int updated = orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
                .setSql("paid_amount = COALESCE(paid_amount, 0) + {0}", payment.getAmount())
                .eq(HolidaysOrder::getId, orderId));
            paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
                .set(HolidaysOrderPayment::getStatus, PaymentStatus.PAID)
                .set(HolidaysOrderPayment::getStripeCheckoutSessionId, string(object.get("id")))
                .set(HolidaysOrderPayment::getStripePaymentIntentId, paymentIntent)
                .set(HolidaysOrderPayment::getPaidTime, LocalDateTime.now(stripeClock))
                .eq(HolidaysOrderPayment::getId, payment.getId()));
            if (updated > 0) {
                eventRecorder.record(orderId, null, null, "AMENDMENT_PAYMENT_RECEIVED",
                    "Extra payment of " + payment.getAmount() + " " + order.getCurrency() + " received for a booking change", null);
            }
            return null;
        }
        // Deposit or full payment: the order's initial payment, which holds its seats against a
        // deadline until it clears.
        if (!Integer.valueOf(0).equals(order.getStatus()) && !Integer.valueOf(4).equals(order.getStatus())) return null;
        if (order.getPaymentDeadline() == null && order.getCreateTime() != null) {
            order.setPaymentDeadline(order.getCreateTime().plusMinutes(properties.getPaymentExpireMinutes()));
            orderMapper.updateById(order);
        }
        boolean late = Integer.valueOf(4).equals(order.getStatus())
            || (order.getPaymentDeadline() != null && !order.getPaymentDeadline().isAfter(LocalDateTime.now(stripeClock)));
        if (late) {
            if (Integer.valueOf(4).equals(order.getStatus())) {
                // The reservation was already released by an earlier cancellation scan; the only
                // way to honor this late payment now is to win the seats back (#152 B2c).
                if (paymentService.reserveSeatsIfAvailable(order)) {
                    late = false;
                }
            } else {
                // Still pending: nothing has released this order's own seats yet (the
                // cancellation scan hasn't caught up with the elapsed deadline), so a payment
                // that reaches here first can simply be accepted (#152 B2c).
                late = false;
            }
        }
        int targetStatus = PaymentType.DEPOSIT.equals(payment.getPaymentType()) ? 6 : 1;
        int updated = orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
            .set(!late, HolidaysOrder::getStatus, targetStatus)
            .set(HolidaysOrder::getPaidAmount, payment.getAmount())
            .eq(HolidaysOrder::getId, orderId)
            .in(HolidaysOrder::getStatus, 0, 4));
        paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
            .set(HolidaysOrderPayment::getStatus, late ? PaymentStatus.EXPIRED : PaymentStatus.PAID)
            .set(HolidaysOrderPayment::getStripeCheckoutSessionId, string(object.get("id")))
            .set(HolidaysOrderPayment::getStripePaymentIntentId, paymentIntent)
            .set(HolidaysOrderPayment::getPaidTime, LocalDateTime.now(stripeClock))
            .eq(HolidaysOrderPayment::getId, payment.getId()));
        if (!late && updated > 0) {
            // Deferred to after this transaction commits, so a later failure in this same method
            // can never cause the "new booking" email to go out for an order that got rolled back.
            eventPublisher.publishEvent(new OrderPaidEvent(order.getId()));
        }
        return late ? refundService.enqueueLatePaymentRefund(orderId) : null;
    }

    private void markFailed(Map<String, Object> object) {
        Long orderId = metadataOrderId(object);
        if (orderId == null) {
            String paymentIntent = string(object.get("payment_intent"));
            if (StringUtils.isBlank(paymentIntent)) {
                paymentIntent = string(object.get("id"));
            }
            HolidaysOrderPayment payment = paymentMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
                .eq(HolidaysOrderPayment::getStripePaymentIntentId, paymentIntent));
            orderId = payment == null ? null : payment.getOrderId();
        }
        if (orderId == null) {
            return;
        }
        paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
            .set(HolidaysOrderPayment::getStatus, PaymentStatus.PAYMENT_FAILED)
            .set(HolidaysOrderPayment::getFailureCode, string(object.get("last_payment_error")))
            .eq(HolidaysOrderPayment::getOrderId, orderId)
            .notIn(HolidaysOrderPayment::getStatus, PaymentStatus.PAID, PaymentStatus.REFUNDED,
                PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.EXPIRED));
    }

    private void expire(Map<String, Object> object) {
        // An amendment's checkout session expiring (#227 gap 3) never cancels the order or
        // releases seats - it just means this specific extra-payment attempt needs a fresh
        // session next time, unlike the order's own original payment handled below.
        HolidaysOrderPayment payment = paymentForWebhookObject(object);
        if (payment != null && PaymentType.AMENDMENT.equals(payment.getPaymentType())) {
            paymentService.expireAmendmentPayment(payment.getId());
            return;
        }
        Long orderId = metadataOrderId(object);
        if (orderId == null) {
            orderId = payment == null ? null : payment.getOrderId();
        }
        if (orderId != null) {
            paymentService.expireOrder(orderId);
        }
    }

    private void updateRefund(Map<String, Object> object) {
        refundService.updateRefund(string(object.get("id")), string(object.get("status")));
    }

    private void updateChargeRefund(Map<String, Object> object) {
        String paymentIntent = string(object.get("payment_intent"));
        HolidaysOrderPayment payment = paymentMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
            .eq(HolidaysOrderPayment::getStripePaymentIntentId, paymentIntent));
        if (payment == null) {
            return;
        }
        long amountRefunded = number(object.get("amount_refunded"));
        HolidaysOrder order = orderMapper.selectByIdForUpdate(payment.getOrderId());
        if (order == null) {
            return;
        }
        String currency = currencyResolver.resolve(order.getCurrency());
        int scale = java.util.Currency.getInstance(currency.toUpperCase()).getDefaultFractionDigits();
        BigDecimal refunded = BigDecimal.valueOf(amountRefunded).movePointLeft(scale);
        if (refunded.signum() <= 0) return;
        if (order.getRefundedAmount() != null) refunded = refunded.max(order.getRefundedAmount());
        order.setRefundedAmount(refunded);
        orderMapper.updateById(order);
        updatePaymentRefundStatus(order, payment, refunded);
    }

    private void updatePaymentRefundStatus(HolidaysOrder order, HolidaysOrderPayment payment, BigDecimal refunded) {
        BigDecimal paid = order.getPaidAmount() == null ? BigDecimal.ZERO : order.getPaidAmount();
        String status = refunded.compareTo(paid) >= 0 ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED;
        paymentMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrderPayment.class)
            .set(HolidaysOrderPayment::getStatus, status)
            .eq(HolidaysOrderPayment::getId, payment.getId()));
        if (PaymentStatus.REFUNDED.equals(status)) {
            orderMapper.update(null, Wrappers.lambdaUpdate(HolidaysOrder.class)
                .set(HolidaysOrder::getStatus, 5)
                .eq(HolidaysOrder::getId, order.getId())
                .in(HolidaysOrder::getStatus, 1, 2, 3, 4));
        }
    }

    private HolidaysOrderPayment paymentForOrder(Long orderId) {
        return paymentMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
            .eq(HolidaysOrderPayment::getOrderId, orderId)
            .orderByDesc(HolidaysOrderPayment::getId)
            .last("limit 1"));
    }

    private HolidaysOrderPayment paymentForWebhookObject(Map<String, Object> object) {
        String sessionId = string(object.get("id"));
        if (StringUtils.isNotBlank(sessionId)) {
            HolidaysOrderPayment payment = paymentMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
                .eq(HolidaysOrderPayment::getStripeCheckoutSessionId, sessionId)
                .orderByDesc(HolidaysOrderPayment::getId)
                .last("limit 1"));
            if (payment != null) return payment;
        }
        String paymentIntent = string(object.get("payment_intent"));
        if (StringUtils.isBlank(paymentIntent)) {
            paymentIntent = string(object.get("id"));
        }
        return paymentMapper.selectOne(Wrappers.lambdaQuery(HolidaysOrderPayment.class)
            .eq(HolidaysOrderPayment::getStripePaymentIntentId, paymentIntent)
            .orderByDesc(HolidaysOrderPayment::getId)
            .last("limit 1"));
    }

    private Long metadataOrderId(Map<String, Object> object) {
        Map<String, Object> metadata = asMap(object.get("metadata"));
        String value = string(metadata.get("orderId"));
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    private String string(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private long number(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return value == null ? 0 : Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

}
