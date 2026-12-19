package com.boxhilltravel.manager;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.boxhilltravel.core.domain.bo.HolidaysOrderBo;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderEventMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderExtraMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderRefundMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderTravelerMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.manager.domain.bo.OrderCancelBo;
import com.boxhilltravel.manager.domain.bo.StaffTravelerEditBo;
import com.boxhilltravel.manager.service.impl.HolidaysOrderServiceImpl;
import com.boxhilltravel.payment.service.StripePaymentService;
import com.boxhilltravel.payment.service.StripeRefundService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #134: confirm, staff cancel, traveller edit and passport masking. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HolidaysOrderAdminActionsTest {

    @Mock
    private HolidaysOrderMapper orderMapper;
    @Mock
    private HolidaysOrderTravelerMapper travelerMapper;
    @Mock
    private HolidaysOrderExtraMapper extraMapper;
    @Mock
    private HolidaysOrderPaymentMapper paymentMapper;
    @Mock
    private HolidaysOrderRefundMapper refundMapper;
    @Mock
    private HolidaysOrderEventMapper eventMapper;
    @Mock
    private HolidaysDepartureMapper departureMapper;
    @Mock
    private HolidaysTourMapper tourMapper;
    @Mock
    private OrderEventRecorder eventRecorder;
    @Mock
    private StripePaymentService stripePaymentService;
    @Mock
    private StripeRefundService stripeRefundService;
    @Mock
    private NotifyProperties notifyProperties;
    @Mock
    private MailProperties mailProperties;
    @Mock
    private com.boxhilltravel.core.service.TeamNotificationService teamNotificationService;

    private HolidaysOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysOrder.class);
        service = new HolidaysOrderServiceImpl(orderMapper, travelerMapper, extraMapper, paymentMapper, refundMapper,
            eventMapper, departureMapper, tourMapper, eventRecorder, stripePaymentService, stripeRefundService, notifyProperties, mailProperties, teamNotificationService);
        lenient().when(mailProperties.getEnabled()).thenReturn(false);
        ReflectionTestUtils.setField(service, "balanceDueSoonWindowDays", 14);
    }

    private HolidaysOrder orderWithStatus(long id, int status) {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(id);
        order.setStatus(status);
        order.setDepartureId(301L);
        order.setTravelerCount(2);
        order.setOrderNo("BH-TEST" + id);
        return order;
    }

    @Test
    void confirmMovesAPaidOrderToConfirmed() {
        HolidaysOrder order = orderWithStatus(1L, 1);
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(orderMapper.update(any(), any())).thenReturn(1);

        assertEquals(true, service.confirm(1L));

        verify(eventRecorder).recordStatusChange(eq(1L), eq(1), eq(2), any(), any());
    }

    @Test
    void confirmRejectsAnOrderThatIsNotPaid() {
        HolidaysOrder order = orderWithStatus(2L, 0);
        when(orderMapper.selectById(2L)).thenReturn(order);

        assertThrows(ServiceException.class, () -> service.confirm(2L));
    }

    @Test
    void cancelReleasesSeatsAndRecordsTheEvent() {
        HolidaysOrder order = orderWithStatus(3L, 1);
        when(orderMapper.selectById(3L)).thenReturn(order);
        when(orderMapper.update(any(), any())).thenReturn(1);
        OrderCancelBo bo = new OrderCancelBo();
        bo.setReason("Customer requested");

        assertEquals(true, service.cancel(3L, bo));

        verify(stripePaymentService).releaseSeats(order);
        verify(eventRecorder).recordStatusChange(eq(3L), eq(1), eq(4), eq("Customer requested"), any());
        verify(stripeRefundService, never()).createRefund(anyLong(), any(), any());
    }

    @Test
    void cancelWithARefundAmountTriggersTheRefund() {
        HolidaysOrder order = orderWithStatus(4L, 2);
        when(orderMapper.selectById(4L)).thenReturn(order);
        when(orderMapper.update(any(), any())).thenReturn(1);
        OrderCancelBo bo = new OrderCancelBo();
        bo.setReason("Weather");
        bo.setRefundAmount(new BigDecimal("150.00"));

        service.cancel(4L, bo);

        verify(stripeRefundService).createRefund(4L, new BigDecimal("150.00"), "Weather");
    }

    @Test
    void cancelWithNoRefundAmountNeverTriggersARefund() {
        HolidaysOrder order = orderWithStatus(5L, 1);
        when(orderMapper.selectById(5L)).thenReturn(order);
        when(orderMapper.update(any(), any())).thenReturn(1);
        OrderCancelBo bo = new OrderCancelBo();
        bo.setReason("No refund due");

        service.cancel(5L, bo);

        verify(stripeRefundService, never()).createRefund(anyLong(), any(), any());
    }

    @Test
    void cancelRejectsAnAlreadyCancelledOrder() {
        HolidaysOrder order = orderWithStatus(6L, 4);
        when(orderMapper.selectById(6L)).thenReturn(order);
        OrderCancelBo bo = new OrderCancelBo();
        bo.setReason("Too late");

        assertThrows(ServiceException.class, () -> service.cancel(6L, bo));
        verify(stripePaymentService, never()).releaseSeats(any());
    }

    @Test
    void cancelRejectsACompletedOrder() {
        HolidaysOrder order = orderWithStatus(7L, 3);
        when(orderMapper.selectById(7L)).thenReturn(order);
        OrderCancelBo bo = new OrderCancelBo();
        bo.setReason("Change of mind");

        assertThrows(ServiceException.class, () -> service.cancel(7L, bo));
    }

    @Test
    void updateTravelerRejectsATravelerThatBelongsToAnotherOrder() {
        HolidaysOrder order = orderWithStatus(8L, 1);
        when(orderMapper.selectById(8L)).thenReturn(order);
        com.boxhilltravel.core.domain.HolidaysOrderTraveler traveler = new com.boxhilltravel.core.domain.HolidaysOrderTraveler();
        traveler.setId(50L);
        traveler.setOrderId(999L);
        when(travelerMapper.selectById(50L)).thenReturn(traveler);
        StaffTravelerEditBo bo = new StaffTravelerEditBo();

        assertThrows(ServiceException.class, () -> service.updateTraveler(8L, 50L, bo));
    }

    @Test
    void updateTravelerSavesTheNewDetails() {
        HolidaysOrder order = orderWithStatus(9L, 1);
        when(orderMapper.selectById(9L)).thenReturn(order);
        com.boxhilltravel.core.domain.HolidaysOrderTraveler traveler = new com.boxhilltravel.core.domain.HolidaysOrderTraveler();
        traveler.setId(51L);
        traveler.setOrderId(9L);
        traveler.setTravelerNo(1);
        when(travelerMapper.selectById(51L)).thenReturn(traveler);
        StaffTravelerEditBo bo = new StaffTravelerEditBo();
        bo.setFirstName("Jane");
        bo.setLastName("Doe");
        bo.setNationality("Australian");
        bo.setPassportNumber("PA1234567");
        bo.setPassportExpiryDate(java.time.LocalDate.now().plusYears(2));
        bo.setDateOfBirth(java.time.LocalDate.now().minusYears(30));

        service.updateTraveler(9L, 51L, bo);

        assertEquals("Jane", traveler.getFirstName());
        verify(travelerMapper).updateById(traveler);
        verify(eventRecorder).record(eq(9L), eq(null), eq(null), eq("TRAVELER_EDITED"), any(), any());
    }

    @Test
    void queryByIdMasksThePassportWithoutThePiiPermission() {
        HolidaysOrder order = orderWithStatus(10L, 1);
        HolidaysOrderVo vo = new HolidaysOrderVo();
        vo.setId(10L);
        when(orderMapper.selectVoById(10L)).thenReturn(vo);
        com.boxhilltravel.core.domain.vo.HolidaysOrderTravelerVo traveler = new com.boxhilltravel.core.domain.vo.HolidaysOrderTravelerVo();
        traveler.setPassportNumber("PA1234567");
        when(travelerMapper.selectVoList(any())).thenReturn(List.of(traveler));

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.hasPermission("boxhilltravel_manager:order:pii")).thenReturn(false);

            HolidaysOrderVo result = service.queryById(10L);

            String masked = result.getTravelers().get(0).getPassportNumber();
            assertEquals("PA" + "•".repeat(5) + "67", masked);
            assertEquals(9, masked.length(), "the masked value keeps the same length as the real passport number");
        }
    }

    @Test
    void queryByIdShowsTheFullPassportWithThePiiPermission() {
        HolidaysOrder order = orderWithStatus(11L, 1);
        HolidaysOrderVo vo = new HolidaysOrderVo();
        vo.setId(11L);
        when(orderMapper.selectVoById(11L)).thenReturn(vo);
        com.boxhilltravel.core.domain.vo.HolidaysOrderTravelerVo traveler = new com.boxhilltravel.core.domain.vo.HolidaysOrderTravelerVo();
        traveler.setPassportNumber("PA1234567");
        when(travelerMapper.selectVoList(any())).thenReturn(List.of(traveler));

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.hasPermission("boxhilltravel_manager:order:pii")).thenReturn(true);

            HolidaysOrderVo result = service.queryById(11L);

            assertEquals("PA1234567", result.getTravelers().get(0).getPassportNumber());
        }
    }

    @Test
    void queryByIdReturnsEveryPaymentNotJustTheFirstOne() {
        // #230: the admin order detail used to return only the earliest payment row, so staff
        // could never see the balance payment (or its paid date) on a deposit-plan order.
        HolidaysOrderVo vo = new HolidaysOrderVo();
        vo.setId(12L);
        when(orderMapper.selectVoById(12L)).thenReturn(vo);
        com.boxhilltravel.core.domain.vo.HolidaysOrderPaymentVo deposit = new com.boxhilltravel.core.domain.vo.HolidaysOrderPaymentVo();
        deposit.setId(1L);
        deposit.setPaymentType("DEPOSIT");
        deposit.setPaidTime(java.time.LocalDateTime.of(2026, 1, 1, 10, 0));
        com.boxhilltravel.core.domain.vo.HolidaysOrderPaymentVo balance = new com.boxhilltravel.core.domain.vo.HolidaysOrderPaymentVo();
        balance.setId(2L);
        balance.setPaymentType("BALANCE");
        balance.setPaidTime(java.time.LocalDateTime.of(2026, 6, 1, 10, 0));
        when(paymentMapper.selectVoList(any())).thenReturn(List.of(deposit, balance));

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.hasPermission("boxhilltravel_manager:order:pii")).thenReturn(true);

            HolidaysOrderVo result = service.queryById(12L);

            assertEquals(2, result.getPayments().size());
            assertEquals("DEPOSIT", result.getPayments().get(0).getPaymentType());
            assertEquals("BALANCE", result.getPayments().get(1).getPaymentType());
            assertEquals("BALANCE", result.getPayment().getPaymentType(), "the single 'payment' field keeps showing the most recent one");
            assertEquals(balance.getPaidTime(), result.getPayment().getPaidTime());
        }
    }

    @Test
    void getFilterConfigReturnsTheConfiguredBalanceDueSoonWindow() {
        assertEquals(14, service.getFilterConfig().getBalanceDueSoonWindowDays());
    }

    @Test
    void listMarksAnOrderIncompleteWhenAnyTravelerIsMissingAPassport() {
        HolidaysOrderVo complete = new HolidaysOrderVo();
        complete.setId(20L);
        HolidaysOrderVo incomplete = new HolidaysOrderVo();
        incomplete.setId(21L);
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<HolidaysOrderVo> page =
            new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 10);
        page.setRecords(List.of(complete, incomplete));
        page.setTotal(2);
        when(orderMapper.selectVoPage(any(), any())).thenReturn(page);
        when(travelerMapper.selectPassportCompletenessByOrderIds(any()))
            .thenReturn(List.of(Map.of("orderId", 20L, "missing", 0L), Map.of("orderId", 21L, "missing", 1L)));

        var result = service.queryPageList(new HolidaysOrderBo(), new PageQuery());

        assertTrue(result.getRows().stream().filter(row -> row.getId().equals(20L)).findFirst().orElseThrow().getPassportComplete());
        assertFalse(result.getRows().stream().filter(row -> row.getId().equals(21L)).findFirst().orElseThrow().getPassportComplete());
    }

    @Test
    void unlockMovesACompleteOrderBackToPendingConfirmation() {
        HolidaysOrder order = orderWithStatus(30L, 1);
        when(orderMapper.selectById(30L)).thenReturn(order);
        com.boxhilltravel.core.domain.HolidaysOrderTraveler complete = new com.boxhilltravel.core.domain.HolidaysOrderTraveler();
        complete.setPassportNumber("PA1");
        complete.setPassportExpiryDate(java.time.LocalDate.now().plusYears(1));
        when(travelerMapper.selectList(any())).thenReturn(List.of(complete));

        assertEquals(true, service.unlockTravelerDetails(30L));

        ArgumentCaptorWrapper captured = captureOrderUpdate();
        assertTrue(captured.paramValues().contains(com.boxhilltravel.core.constant.TravelerDetailsStatus.PENDING_CONFIRMATION));
        verify(eventRecorder).record(eq(30L), org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.isNull(), eq("TRAVELER_DETAILS_UNLOCKED"), any(), any());
    }

    @Test
    void unlockMovesAnIncompleteOrderToIncomplete() {
        HolidaysOrder order = orderWithStatus(31L, 1);
        when(orderMapper.selectById(31L)).thenReturn(order);
        when(travelerMapper.selectList(any())).thenReturn(List.of(new com.boxhilltravel.core.domain.HolidaysOrderTraveler()));

        service.unlockTravelerDetails(31L);

        ArgumentCaptorWrapper captured = captureOrderUpdate();
        assertTrue(captured.paramValues().contains(com.boxhilltravel.core.constant.TravelerDetailsStatus.INCOMPLETE));
    }

    @Test
    void lockForcesAnOrderToConfirmedRegardlessOfCompleteness() {
        HolidaysOrder order = orderWithStatus(32L, 1);
        when(orderMapper.selectById(32L)).thenReturn(order);

        assertEquals(true, service.lockTravelerDetails(32L));

        ArgumentCaptorWrapper captured = captureOrderUpdate();
        assertTrue(captured.paramValues().contains(com.boxhilltravel.core.constant.TravelerDetailsStatus.CONFIRMED));
        verify(eventRecorder).record(eq(32L), org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.isNull(), eq("TRAVELER_DETAILS_LOCKED"), any(), any());
    }

    private record ArgumentCaptorWrapper(java.util.Collection<Object> paramValues) {
    }

    private ArgumentCaptorWrapper captureOrderUpdate() {
        org.mockito.ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<HolidaysOrder>> captor =
            org.mockito.ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(orderMapper).update(org.mockito.ArgumentMatchers.isNull(), captor.capture());
        return new ArgumentCaptorWrapper(captor.getValue().getParamNameValuePairs().values());
    }

    /** #136: "balance due soon / overdue" admin filter. */
    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<HolidaysOrder> queryWrapperFor(HolidaysOrderBo bo) {
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<HolidaysOrderVo> page =
            new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, 10);
        page.setRecords(List.of());
        page.setTotal(0);
        when(orderMapper.selectVoPage(any(), any())).thenReturn(page);

        service.queryPageList(bo, new PageQuery());

        ArgumentCaptor<LambdaQueryWrapper<HolidaysOrder>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(orderMapper).selectVoPage(any(), captor.capture());
        LambdaQueryWrapper<HolidaysOrder> wrapper = captor.getValue();
        // getParamNameValuePairs() is a live view backed by lazy WHERE-clause segment merging;
        // it isn't fully populated until getSqlSegment() has been evaluated at least once.
        wrapper.getSqlSegment();
        return wrapper;
    }

    @Test
    void overdueBalanceFilterMatchesDepositPaidOrdersPastTheirDueDate() {
        HolidaysOrderBo bo = new HolidaysOrderBo();
        bo.setBalanceFilter("OVERDUE");

        LambdaQueryWrapper<HolidaysOrder> wrapper = queryWrapperFor(bo);

        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(OrderStatusCode.DEPOSIT_PAID), "filters to deposit-paid orders");
        assertTrue(params.contains(LocalDate.now()), "compares the balance due date against today");
    }

    @Test
    void dueSoonBalanceFilterUsesTheConfiguredWindow() {
        HolidaysOrderBo bo = new HolidaysOrderBo();
        bo.setBalanceFilter("DUE_SOON");

        LambdaQueryWrapper<HolidaysOrder> wrapper = queryWrapperFor(bo);

        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(OrderStatusCode.DEPOSIT_PAID), "filters to deposit-paid orders");
        assertTrue(params.contains(LocalDate.now().plusDays(14)), "upper bound is today plus the configured window");
    }

    @Test
    void noBalanceFilterLeavesTheDueDateUnconstrained() {
        LambdaQueryWrapper<HolidaysOrder> wrapper = queryWrapperFor(new HolidaysOrderBo());

        assertFalse(wrapper.getParamNameValuePairs().values().contains(OrderStatusCode.DEPOSIT_PAID),
            "an order list with no balance filter should not be narrowed to deposit-paid orders");
    }

    /** Avoids a magic number in the assertions above; kept local since it's test-only. */
    private interface OrderStatusCode {
        Integer DEPOSIT_PAID = com.boxhilltravel.core.constant.OrderStatus.DEPOSIT_PAID.getCode();
    }
}
