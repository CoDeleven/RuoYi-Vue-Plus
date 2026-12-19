package com.boxhilltravel.payment;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.constant.PaymentType;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.payment.config.StripeProperties;
import com.boxhilltravel.payment.service.StripeCurrencyResolver;
import com.boxhilltravel.payment.service.StripePaymentService;
import com.boxhilltravel.payment.service.StripeRefundService;
import com.boxhilltravel.payment.service.StripeWebhookService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #227 gap 3: a {@code checkout.session.expired} event for a free-booking-change amendment
 * (#137) must expire only that payment row - unlike the order's own original payment, an
 * amendment never cancels the order or releases seats. */
@Tag("dev")
class AmendmentSessionExpiryWebhookTest {

    private HolidaysOrderPaymentMapper payments;
    private StripePaymentService paymentService;
    private StripeWebhookService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysOrderPayment.class);
        payments = mock(HolidaysOrderPaymentMapper.class);
        paymentService = mock(StripePaymentService.class);
        HolidaysOrderMapper orders = mock(HolidaysOrderMapper.class);
        StripeCurrencyResolver currencies = mock(StripeCurrencyResolver.class);

        service = new StripeWebhookService(new StripeProperties(), null, paymentService,
            currencies, mock(StripeRefundService.class), null, orders, payments,
            mock(ApplicationEventPublisher.class), Clock.systemDefaultZone(),
            mock(com.boxhilltravel.core.service.TeamNotificationService.class), mock(OrderEventRecorder.class));
    }

    @Test
    void anExpiredAmendmentSessionExpiresOnlyThatPaymentRowNotTheOrder() {
        HolidaysOrderPayment amendment = new HolidaysOrderPayment();
        amendment.setId(888L);
        amendment.setOrderId(301L);
        amendment.setPaymentType(PaymentType.AMENDMENT);
        amendment.setStripeCheckoutSessionId("cs_expiring_amendment");
        when(payments.selectOne(any(Wrapper.class))).thenReturn(amendment);

        ReflectionTestUtils.invokeMethod(service, "expire",
            Map.of("id", "cs_expiring_amendment", "payment_intent", "pi_expiring_amendment"));

        verify(paymentService).expireAmendmentPayment(888L);
        verify(paymentService, never()).expireOrder(anyLong());
    }

    @Test
    void anExpiredOriginalPaymentSessionStillGoesThroughTheOrderLevelExpiry() {
        HolidaysOrderPayment original = new HolidaysOrderPayment();
        original.setId(889L);
        original.setOrderId(302L);
        original.setPaymentType(PaymentType.FULL);
        original.setStripeCheckoutSessionId("cs_expiring_original");
        when(payments.selectOne(any(Wrapper.class))).thenReturn(original);

        ReflectionTestUtils.invokeMethod(service, "expire",
            Map.of("id", "cs_expiring_original", "payment_intent", "pi_expiring_original"));

        verify(paymentService, never()).expireAmendmentPayment(anyLong());
        verify(paymentService).expireOrder(302L);
    }
}
