package com.boxhilltravel.payment;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.constant.PaymentType;
import com.boxhilltravel.core.domain.HolidaysOrder;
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

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** #136: a deposit-plan order's two payments must land on the right status and amount, each
 * compared against what that specific payment is for rather than the order's full total. */
@Tag("dev")
class StripeDepositBalanceWebhookTest {

    private HolidaysOrder order;
    private HolidaysOrderPayment payment;
    private StripeWebhookService service;
    private final List<LambdaUpdateWrapper<HolidaysOrder>> orderUpdates = new ArrayList<>();
    private final List<LambdaUpdateWrapper<HolidaysOrderPayment>> paymentUpdates = new ArrayList<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysOrder.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysOrderPayment.class);
        HolidaysOrderMapper orders = mock(HolidaysOrderMapper.class);
        HolidaysOrderPaymentMapper payments = mock(HolidaysOrderPaymentMapper.class);
        StripeCurrencyResolver currencies = mock(StripeCurrencyResolver.class);
        order = new HolidaysOrder();
        order.setId(301L);
        order.setCurrency("usd");
        order.setTotalAmount(new BigDecimal("2000.00"));
        order.setPaidAmount(BigDecimal.ZERO);
        order.setDepositAmount(new BigDecimal("500.00"));
        order.setBalanceAmount(new BigDecimal("1500.00"));
        payment = new HolidaysOrderPayment();
        payment.setId(401L);
        payment.setOrderId(order.getId());
        payment.setStripeCheckoutSessionId("cs_test_deposit");
        when(orders.selectById(order.getId())).thenReturn(order);
        when(orders.selectByIdForUpdate(order.getId())).thenReturn(order);
        when(payments.selectOne(any(Wrapper.class))).thenReturn(payment);
        when(payments.selectById(payment.getId())).thenReturn(payment);
        when(currencies.resolve("usd")).thenReturn("usd");
        when(orders.update(isNull(), any(Wrapper.class))).thenAnswer(invocation -> {
            orderUpdates.add(invocation.getArgument(1));
            return 1;
        });
        when(payments.update(isNull(), any(Wrapper.class))).thenAnswer(invocation -> {
            paymentUpdates.add(invocation.getArgument(1));
            return 1;
        });
        service = new StripeWebhookService(new StripeProperties(), null, mock(StripePaymentService.class),
            currencies, mock(StripeRefundService.class), null, orders, payments,
            mock(ApplicationEventPublisher.class), Clock.systemDefaultZone(), mock(com.boxhilltravel.core.service.TeamNotificationService.class),
            mock(OrderEventRecorder.class));
    }

    @Test
    void depositPaymentMovesAPendingOrderToDepositPaidForTheDepositAmountOnly() {
        order.setStatus(0);
        payment.setPaymentType(PaymentType.DEPOSIT);
        payment.setAmount(new BigDecimal("500.00"));

        ReflectionTestUtils.invokeMethod(service, "markPaid", checkout(50000L));

        assertTrue(orderUpdates.stream().anyMatch(u -> u.getParamNameValuePairs().containsValue(6)),
            "a paid deposit must move the order to DEPOSIT_PAID (6), not PAID");
        assertTrue(orderUpdates.stream().anyMatch(u -> u.getParamNameValuePairs().containsValue(new BigDecimal("500.00"))),
            "paidAmount must reflect only the deposit that was actually collected");
    }

    @Test
    void depositCheckoutRejectsAnAmountThatDoesNotMatchTheDepositRow() {
        order.setStatus(0);
        payment.setPaymentType(PaymentType.DEPOSIT);
        payment.setAmount(new BigDecimal("500.00"));

        // Sends the order's full total instead of the deposit amount: must not be accepted as a match.
        org.junit.jupiter.api.Assertions.assertThrows(org.dromara.common.core.exception.ServiceException.class,
            () -> ReflectionTestUtils.invokeMethod(service, "markPaid", checkout(200000L)));
    }

    @Test
    void balancePaymentMovesADepositPaidOrderToPaidForTheFullTotal() {
        order.setStatus(6);
        order.setPaidAmount(new BigDecimal("500.00"));
        payment.setPaymentType(PaymentType.BALANCE);
        payment.setAmount(new BigDecimal("1500.00"));

        ReflectionTestUtils.invokeMethod(service, "markPaid", checkout(150000L));

        assertTrue(orderUpdates.stream().anyMatch(u -> u.getParamNameValuePairs().containsValue(1)),
            "a paid balance must move the order to PAID (1)");
        assertTrue(orderUpdates.stream().anyMatch(u -> u.getParamNameValuePairs().containsValue(new BigDecimal("2000.00"))),
            "paidAmount must now reflect the full total, deposit plus balance");
    }

    @Test
    void balancePaymentIsIgnoredUnlessTheOrderIsActuallyDepositPaid() {
        order.setStatus(1); // already fully paid by some other path
        payment.setPaymentType(PaymentType.BALANCE);
        payment.setAmount(new BigDecimal("1500.00"));

        ReflectionTestUtils.invokeMethod(service, "markPaid", checkout(150000L));

        assertFalse(orderUpdates.stream().anyMatch(u -> u.getParamNameValuePairs().containsValue(1)),
            "must not re-apply an already-settled balance payment");
    }

    @Test
    void duplicateDeliveryOfAnAlreadyPaidPaymentIsIgnored() {
        order.setStatus(6);
        payment.setPaymentType(PaymentType.BALANCE);
        payment.setAmount(new BigDecimal("1500.00"));
        payment.setStatus(com.boxhilltravel.payment.constant.PaymentStatus.PAID);
        payment.setPaidTime(LocalDateTime.now());

        ReflectionTestUtils.invokeMethod(service, "markPaid", checkout(150000L));

        assertTrue(orderUpdates.isEmpty(), "a second delivery of the same success event must be a no-op");
    }

    private Map<String, Object> checkout(long amountMinor) {
        return Map.of("id", "cs_test_deposit", "currency", "usd", "amount_total", amountMinor,
            "payment_intent", "pi_test_deposit", "payment_status", "paid");
    }
}
