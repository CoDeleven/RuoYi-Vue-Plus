package com.boxhilltravel.manager;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.constant.PaymentType;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.domain.HolidaysOrderTraveler;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderEventMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderExtraMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderRefundMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderTravelerMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.core.service.TeamNotificationService;
import com.boxhilltravel.manager.domain.bo.AddTravelerBo;
import com.boxhilltravel.manager.domain.bo.AdjustDatesBo;
import com.boxhilltravel.manager.domain.bo.ChangeDepartureBo;
import com.boxhilltravel.manager.domain.bo.RemoveTravelerBo;
import com.boxhilltravel.manager.domain.bo.RoomArrangementBo;
import com.boxhilltravel.manager.domain.bo.StaffTravelerEditBo;
import com.boxhilltravel.manager.service.impl.HolidaysOrderServiceImpl;
import com.boxhilltravel.payment.service.StripePaymentService;
import com.boxhilltravel.payment.service.StripeRefundService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mail.config.properties.MailProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #137: free booking changes. Covers the price-difference orchestration (amendment payment vs
 * refund vs no-op), the seat check on a departure move/add, and the odd-traveller-count flag on
 * removal. The underlying cancellation-charge math itself is covered by
 * {@code CancellationChargeCalculatorTest}; these tests only check that removeTraveler wires it up
 * and acts on the result correctly. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HolidaysOrderAmendmentsTest {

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
    private com.boxhilltravel.core.config.NotifyProperties notifyProperties;
    @Mock
    private MailProperties mailProperties;
    @Mock
    private TeamNotificationService teamNotificationService;

    private HolidaysOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "test");
        TableInfoHelper.initTableInfo(assistant, HolidaysOrder.class);
        TableInfoHelper.initTableInfo(assistant, HolidaysOrderPayment.class);
        TableInfoHelper.initTableInfo(assistant, HolidaysOrderTraveler.class);
        TableInfoHelper.initTableInfo(assistant, HolidaysDeparture.class);
        service = new HolidaysOrderServiceImpl(orderMapper, travelerMapper, extraMapper, paymentMapper, refundMapper,
            eventMapper, departureMapper, tourMapper, eventRecorder, stripePaymentService, stripeRefundService,
            notifyProperties, mailProperties, teamNotificationService);
        lenient().when(mailProperties.getEnabled()).thenReturn(false);
    }

    private HolidaysOrder baseOrder() {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(1L);
        order.setOrderNo("BHT0001");
        order.setStatus(1); // PAID
        order.setTourId(10L);
        order.setDepartureId(100L);
        order.setDepartureDate(LocalDate.now().plusDays(400));
        order.setReturnDate(LocalDate.now().plusDays(410));
        order.setTravelerCount(2);
        order.setSingleRooms(0);
        order.setUnitPrice(new BigDecimal("1000.00"));
        order.setSingleSupplement(new BigDecimal("200.00"));
        order.setTourAmount(new BigDecimal("2000.00"));
        order.setSingleSupplementAmount(BigDecimal.ZERO);
        order.setExtrasAmount(BigDecimal.ZERO);
        order.setTotalAmount(new BigDecimal("2000.00"));
        order.setPaidAmount(new BigDecimal("2000.00"));
        order.setCurrency("AUD");
        return order;
    }

    @Test
    void roomArrangementIncreaseCreatesAPendingAmendmentPaymentAndNoRefund() {
        HolidaysOrder order = baseOrder();
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);
        when(paymentMapper.selectCount(any())).thenReturn(0L);

        RoomArrangementBo bo = new RoomArrangementBo();
        bo.setSingleRooms(1);
        service.changeRoomArrangement(1L, bo);

        ArgumentCaptor<HolidaysOrderPayment> captor = ArgumentCaptor.forClass(HolidaysOrderPayment.class);
        verify(paymentMapper, times(1)).insert(captor.capture());
        assertEquals(PaymentType.AMENDMENT, captor.getValue().getPaymentType());
        assertEquals(0, captor.getValue().getAmount().compareTo(new BigDecimal("200.00")));
        verify(stripeRefundService, never()).createRefund(any(), any(), anyString());
    }

    @Test
    void roomArrangementDecreaseTriggersARefundAndNoPendingPayment() {
        HolidaysOrder order = baseOrder();
        order.setSingleRooms(1);
        order.setSingleSupplementAmount(new BigDecimal("200.00"));
        order.setTotalAmount(new BigDecimal("2200.00"));
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);

        RoomArrangementBo bo = new RoomArrangementBo();
        bo.setSingleRooms(0);
        service.changeRoomArrangement(1L, bo);

        verify(stripeRefundService, times(1)).createRefund(eq(1L), eq(new BigDecimal("200.00")), anyString());
        verify(paymentMapper, never()).insert(any(HolidaysOrderPayment.class));
    }

    @Test
    void roomArrangementWithNoActualPriceChangeDoesNeitherPaymentNorRefund() {
        HolidaysOrder order = baseOrder();
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);

        RoomArrangementBo bo = new RoomArrangementBo();
        bo.setSingleRooms(0);
        service.changeRoomArrangement(1L, bo);

        verify(paymentMapper, never()).insert(any(HolidaysOrderPayment.class));
        verify(stripeRefundService, never()).createRefund(any(), any(), anyString());
    }

    @Test
    void changingDepartureFailsCleanlyWhenTheNewDepartureHasNoSeats() {
        HolidaysOrder order = baseOrder();
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);
        HolidaysDeparture newDeparture = new HolidaysDeparture();
        newDeparture.setId(200L);
        newDeparture.setTourId(10L);
        newDeparture.setStatus(1);
        newDeparture.setDepartureDate(LocalDate.now().plusDays(500));
        when(departureMapper.selectById(200L)).thenReturn(newDeparture);
        when(stripePaymentService.reserveSeatsIfAvailable(any())).thenReturn(false);

        ChangeDepartureBo bo = new ChangeDepartureBo();
        bo.setNewDepartureId(200L);

        assertThrows(ServiceException.class, () -> service.changeDeparture(1L, bo));
        // Nothing about the order's existing seats or amounts should have moved.
        verify(stripePaymentService, never()).releaseSeats(any());
        verify(orderMapper, never()).updateById(any(HolidaysOrder.class));
    }

    @Test
    void addingATravelerFailsCleanlyWhenTheDepartureHasNoSeats() {
        HolidaysOrder order = baseOrder();
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);
        when(stripePaymentService.reserveSeatsIfAvailable(any())).thenReturn(false);

        AddTravelerBo bo = new AddTravelerBo();
        bo.setFirstName("Jane");
        bo.setLastName("Doe");
        bo.setDateOfBirth(LocalDate.of(1990, 1, 1));
        bo.setNationality("AU");
        bo.setPassportNumber("P1234567");
        bo.setPassportExpiryDate(LocalDate.now().plusYears(5));

        assertThrows(ServiceException.class, () -> service.addTraveler(1L, bo));
        verify(travelerMapper, never()).insert(any(HolidaysOrderTraveler.class));
    }

    @Test
    void removingATravelerLeavingAnOddCountFlagsTheRoomArrangementForReask() {
        // 4 travellers sharing in pairs (0 single rooms) pair up fine; removing one leaves 3,
        // which can no longer split evenly into twin rooms.
        HolidaysOrder order = baseOrder();
        order.setTravelerCount(4);
        order.setTourAmount(new BigDecimal("4000.00"));
        order.setTotalAmount(new BigDecimal("4000.00"));
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);
        HolidaysOrderTraveler traveler = new HolidaysOrderTraveler();
        traveler.setId(5L);
        traveler.setOrderId(1L);
        traveler.setTravelerNo(4);
        traveler.setFirstName("John");
        traveler.setLastName("Smith");
        when(travelerMapper.selectById(5L)).thenReturn(traveler);

        service.removeTraveler(1L, 5L, new RemoveTravelerBo());

        ArgumentCaptor<String> noteCaptor = ArgumentCaptor.forClass(String.class);
        verify(eventRecorder).record(eq(1L), eq(null), eq(null), eq("TRAVELER_REMOVED"), noteCaptor.capture(), any());
        assertTrue(noteCaptor.getValue().contains("odd number"));
        assertEquals(3, order.getTravelerCount());
    }

    @Test
    void removingTheOnlyTravelerIsRejected() {
        HolidaysOrder order = baseOrder();
        order.setTravelerCount(1);
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);

        assertThrows(ServiceException.class, () -> service.removeTraveler(1L, 5L, new RemoveTravelerBo()));
    }

    @Test
    void replacingATravelerLogsADistinctEventTypeFromAnOrdinaryEdit() {
        HolidaysOrder order = baseOrder();
        when(orderMapper.selectById(1L)).thenReturn(order);
        HolidaysOrderTraveler traveler = new HolidaysOrderTraveler();
        traveler.setId(5L);
        traveler.setOrderId(1L);
        traveler.setTravelerNo(1);
        traveler.setFirstName("Old");
        traveler.setLastName("Name");
        when(travelerMapper.selectById(5L)).thenReturn(traveler);

        StaffTravelerEditBo bo = new StaffTravelerEditBo();
        bo.setFirstName("New");
        bo.setLastName("Person");
        bo.setDateOfBirth(LocalDate.of(1985, 5, 5));
        bo.setNationality("NZ");
        bo.setPassportNumber("Z7654321");
        bo.setPassportExpiryDate(LocalDate.now().plusYears(3));

        service.replaceTraveler(1L, 5L, bo);

        verify(eventRecorder).record(eq(1L), eq(null), eq(null), eq("TRAVELER_REPLACED"), anyString(), any());
        verify(paymentMapper, never()).insert(any(HolidaysOrderPayment.class));
    }

    @Test
    void adjustingDatesRejectsAReturnDateBeforeDeparture() {
        HolidaysOrder order = baseOrder();
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);

        AdjustDatesBo bo = new AdjustDatesBo();
        bo.setReturnDate(order.getDepartureDate().minusDays(1));

        assertThrows(ServiceException.class, () -> service.adjustDates(1L, bo));
    }

    @Test
    void adjustingDatesIsFreeAndNeverTouchesPaymentOrRefund() {
        HolidaysOrder order = baseOrder();
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);

        AdjustDatesBo bo = new AdjustDatesBo();
        bo.setDepartureDate(order.getDepartureDate().plusDays(1));

        service.adjustDates(1L, bo);

        verify(paymentMapper, never()).insert(any(HolidaysOrderPayment.class));
        verify(stripeRefundService, never()).createRefund(any(), any(), anyString());
        verify(eventRecorder).record(eq(1L), eq(null), eq(null), eq("DATES_ADJUSTED"), anyString(), any());
    }

    @Test
    void anAmendableOrderCannotBeChangedOnceCancelled() {
        HolidaysOrder order = baseOrder();
        order.setStatus(4); // CANCELLED
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);

        RoomArrangementBo bo = new RoomArrangementBo();
        bo.setSingleRooms(1);
        assertThrows(ServiceException.class, () -> service.changeRoomArrangement(1L, bo));
    }

}
