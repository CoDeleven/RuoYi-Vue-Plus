package com.boxhilltravel.payment;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.constant.PaymentType;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.payment.config.StripeProperties;
import com.boxhilltravel.payment.constant.PaymentStatus;
import com.boxhilltravel.payment.domain.vo.PaymentCheckoutVo;
import com.boxhilltravel.payment.domain.vo.PaymentStatusVo;
import com.boxhilltravel.payment.service.StripeCurrencyResolver;
import com.boxhilltravel.payment.service.StripePaymentService;
import com.stripe.StripeClient;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.checkout.SessionCreateParams;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #227: a free-booking-change amendment payment (#137) that failed, expired or is sitting on a
 * deposit-paid order must still be payable, reported correctly, and expirable on its own without
 * ever touching the order's own status, seats, or a different (BALANCE) payment. */
@Tag("dev")
class AmendmentPaymentGapsTest {

    private HolidaysOrder order;
    private HolidaysOrderPayment amendment;
    private HolidaysOrderMapper orders;
    private HolidaysOrderPaymentMapper payments;
    private StripeClient stripe;
    private StripePaymentService paymentService;
    private Clock clock;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysOrder.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysOrderPayment.class);
        orders = mock(HolidaysOrderMapper.class);
        payments = mock(HolidaysOrderPaymentMapper.class);
        StripeCurrencyResolver currencies = mock(StripeCurrencyResolver.class);
        when(currencies.resolve("usd")).thenReturn("usd");

        order = new HolidaysOrder();
        order.setId(301L);
        order.setCustomerUserId(55L);
        order.setOrderNo("BH-TEST301");
        order.setTourName("Test tour");
        order.setCurrency("usd");
        order.setTotalAmount(new BigDecimal("2000.00"));
        order.setPaidAmount(new BigDecimal("2000.00"));
        order.setBalanceAmount(new BigDecimal("999.00"));

        amendment = new HolidaysOrderPayment();
        amendment.setId(777L);
        amendment.setOrderId(order.getId());
        amendment.setPaymentType(PaymentType.AMENDMENT);
        amendment.setAmount(new BigDecimal("77.00"));
        amendment.setCurrency("usd");

        when(orders.selectByIdForUpdate(order.getId())).thenReturn(order);
        when(orders.selectOne(any(Wrapper.class))).thenReturn(order);
        when(payments.selectOne(any(Wrapper.class))).thenReturn(amendment);
        when(payments.exists(any(Wrapper.class))).thenReturn(true);

        stripe = mock(StripeClient.class, RETURNS_DEEP_STUBS);
        Session created = new Session();
        created.setId("cs_new_amendment");
        created.setUrl("https://checkout.stripe.com/c/fresh");
        created.setExpiresAt(Clock.systemUTC().instant().getEpochSecond() + 3600);
        when(stripe.v1().checkout().sessions().create(any(SessionCreateParams.class), any(RequestOptions.class)))
            .thenReturn(created);

        ObjectProvider<StripeClient> clientProvider = mock(ObjectProvider.class);
        when(clientProvider.getIfAvailable()).thenReturn(stripe);

        StripeProperties properties = new StripeProperties();
        properties.setEnabled(true);
        properties.setSuccessUrl("https://example.test/success");
        properties.setCancelUrl("https://example.test/cancel");

        HolidaysDepartureMapper departures = mock(HolidaysDepartureMapper.class);
        clock = Clock.systemUTC();
        paymentService = new StripePaymentService(properties, clientProvider, currencies, orders, payments, departures, clock);
    }

    @Test
    void aPreviouslyFailedAmendmentCanBeRetriedInsteadOfThrowingOrderAlreadyPaid() {
        order.setStatus(1); // PAID
        amendment.setStatus(PaymentStatus.PAYMENT_FAILED);

        PaymentCheckoutVo checkout = paymentService.createCheckoutSession(order.getId(), 55L);

        assertEquals("cs_new_amendment", checkout.getSessionId());
        assertEquals(new BigDecimal("77.00"), checkout.getAmount());
    }

    @Test
    void anExpiredAmendmentSessionCanBeRetried() {
        order.setStatus(1);
        amendment.setStatus(PaymentStatus.EXPIRED);

        PaymentCheckoutVo checkout = paymentService.createCheckoutSession(order.getId(), 55L);

        assertEquals("cs_new_amendment", checkout.getSessionId());
    }

    @Test
    void aStaleCheckoutCreatedAmendmentPastItsOwnExpiryGetsAFreshSession() {
        order.setStatus(1);
        amendment.setStatus(PaymentStatus.CHECKOUT_CREATED);
        amendment.setStripeCheckoutSessionId("cs_old_amendment");
        amendment.setCheckoutExpiresAt(LocalDateTime.now(clock).minusMinutes(5)); // already past

        PaymentCheckoutVo checkout = paymentService.createCheckoutSession(order.getId(), 55L);

        assertEquals("cs_new_amendment", checkout.getSessionId(), "a session whose own expiry has passed must not be reused");
    }

    @Test
    void aDepositPaidOrderWithAnOutstandingAmendmentGetsTheAmendmentSessionNotABalanceSession() {
        order.setStatus(6); // DEPOSIT_PAID
        amendment.setStatus(PaymentStatus.CHECKOUT_CREATED);
        amendment.setStripeCheckoutSessionId("cs_old_amendment");
        amendment.setCheckoutExpiresAt(LocalDateTime.now(clock).minusMinutes(5));

        PaymentCheckoutVo checkout = paymentService.createCheckoutSession(order.getId(), 55L);

        assertEquals(new BigDecimal("77.00"), checkout.getAmount(), "must charge the amendment's own amount, not the order's balance");
        verify(payments, never()).insert(any(HolidaysOrderPayment.class));
    }

    @Test
    void queryPaymentStatusReportsTheOutstandingAmendmentNotJustTheLatestRowByBlindId() {
        order.setStatus(1);
        amendment.setStatus(PaymentStatus.CHECKOUT_CREATED);
        amendment.setStripeCheckoutSessionId("cs_amendment_live");

        PaymentStatusVo status = paymentService.queryPaymentStatus(order.getId(), 55L);

        assertEquals(PaymentType.AMENDMENT, status.getPaymentType());
        assertEquals(PaymentStatus.CHECKOUT_CREATED, status.getPaymentStatus());
        assertEquals("cs_amendment_live", status.getStripeCheckoutSessionId());
    }

    @Test
    void expireAmendmentPaymentOnlyMovesAnInFlightAmendmentRow() {
        when(payments.update(isNull(), any(Wrapper.class))).thenReturn(1);
        assertTrue(paymentService.expireAmendmentPayment(777L));
    }

    @Test
    void expireAmendmentPaymentIsANoOpOnceTheRowIsNoLongerInFlight() {
        when(payments.update(isNull(), any(Wrapper.class))).thenReturn(0);
        assertFalse(paymentService.expireAmendmentPayment(777L),
            "a stale expiry for a row already resolved (paid, or already retried with a new session) must not change it");
    }
}
