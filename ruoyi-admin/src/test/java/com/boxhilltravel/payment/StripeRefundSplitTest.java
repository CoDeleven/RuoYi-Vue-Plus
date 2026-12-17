package com.boxhilltravel.payment;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.domain.HolidaysOrderRefund;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderRefundMapper;
import com.boxhilltravel.payment.config.StripeProperties;
import com.boxhilltravel.payment.service.StripeCurrencyResolver;
import com.boxhilltravel.payment.service.StripePaymentService;
import com.boxhilltravel.payment.service.StripeRefundService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.dromara.common.core.exception.ServiceException;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** #136: refunding a deposit-plan order that has paid both its deposit and balance must split
 * across both Stripe payment intents, since neither alone can cover the full refund. */
@Tag("dev")
class StripeRefundSplitTest {

    private HolidaysOrder order;
    private HolidaysOrderPayment deposit;
    private HolidaysOrderPayment balance;
    private StripeRefundService service;
    private final List<HolidaysOrderRefund> inserted = new ArrayList<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        StripeProperties properties = new StripeProperties();
        properties.setEnabled(true);
        HolidaysOrderMapper orders = mock(HolidaysOrderMapper.class);
        HolidaysOrderPaymentMapper payments = mock(HolidaysOrderPaymentMapper.class);
        HolidaysOrderRefundMapper refunds = mock(HolidaysOrderRefundMapper.class);
        StripeCurrencyResolver currencies = mock(StripeCurrencyResolver.class);

        order = new HolidaysOrder();
        order.setId(501L);
        order.setCurrency("usd");
        order.setPaidAmount(new BigDecimal("2000.00"));
        order.setRefundedAmount(BigDecimal.ZERO);

        deposit = new HolidaysOrderPayment();
        deposit.setId(601L);
        deposit.setOrderId(order.getId());
        deposit.setAmount(new BigDecimal("500.00"));
        deposit.setStripePaymentIntentId("pi_deposit");

        balance = new HolidaysOrderPayment();
        balance.setId(602L);
        balance.setOrderId(order.getId());
        balance.setAmount(new BigDecimal("1500.00"));
        balance.setStripePaymentIntentId("pi_balance");

        when(orders.selectByIdForUpdate(order.getId())).thenReturn(order);
        when(payments.selectList(any(Wrapper.class))).thenReturn(List.of(deposit, balance));
        when(refunds.selectList(any(Wrapper.class))).thenReturn(List.of());
        when(currencies.resolve("usd")).thenReturn("usd");
        when(refunds.insert(any(HolidaysOrderRefund.class))).thenAnswer(invocation -> {
            HolidaysOrderRefund record = invocation.getArgument(0);
            record.setId((long) (700 + inserted.size()));
            inserted.add(record);
            return 1;
        });

        ObjectProvider<StripeRefundService> selfProvider = mock(ObjectProvider.class);
        service = new StripeRefundService(properties, mock(ObjectProvider.class), selfProvider, currencies,
            orders, payments, refunds, mock(StripePaymentService.class), Clock.systemDefaultZone());
    }

    @Test
    void aRefundWithinTheDepositAloneCreatesOnlyOneRecord() {
        List<Long> refundIds = service.prepareRefund(order.getId(), new BigDecimal("300.00"), "Partial");

        assertEquals(1, refundIds.size());
        assertEquals(1, inserted.size());
        assertEquals(deposit.getId(), inserted.get(0).getPaymentId());
        assertEquals(new BigDecimal("300.00"), inserted.get(0).getAmount());
    }

    @Test
    void aRefundLargerThanEitherPaymentAloneSplitsAcrossBoth() {
        List<Long> refundIds = service.prepareRefund(order.getId(), new BigDecimal("1800.00"), "Cancellation");

        assertEquals(2, refundIds.size());
        assertEquals(deposit.getId(), inserted.get(0).getPaymentId(), "the deposit, the older payment, is taken first");
        assertEquals(new BigDecimal("500.00"), inserted.get(0).getAmount(), "capped at what the deposit's own intent was charged");
        assertEquals(balance.getId(), inserted.get(1).getPaymentId());
        assertEquals(new BigDecimal("1300.00"), inserted.get(1).getAmount(), "the remainder comes from the balance's intent");
    }

    @Test
    void aRefundOfExactlyTheFullPaidAmountTakesBothPaymentsInFull() {
        List<Long> refundIds = service.prepareRefund(order.getId(), new BigDecimal("2000.00"), "Full cancellation");

        assertEquals(2, refundIds.size());
        assertEquals(new BigDecimal("500.00"), inserted.get(0).getAmount());
        assertEquals(new BigDecimal("1500.00"), inserted.get(1).getAmount());
    }

    @Test
    void aRefundAboveWhatWasEverPaidIsRejected() {
        assertThrows(ServiceException.class,
            () -> service.prepareRefund(order.getId(), new BigDecimal("2000.01"), "Too much"));
        assertEquals(0, inserted.size());
    }
}
