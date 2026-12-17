package com.boxhilltravel.manager;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderEventMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderExtraMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderRefundMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderTravelerMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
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

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #152 B5: orders should auto-complete once the trip is over, so reviews become possible
 * without a manual click; marking one complete before the return date needs an explicit override. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HolidaysOrderAutoCompleteTest {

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
    }

    @Test
    void autoCompleteOnlyTouchesPaidOrConfirmedOrdersPastTheirReturnDate() {
        HolidaysOrder eligible = new HolidaysOrder();
        eligible.setId(1L);
        eligible.setStatus(1);
        when(orderMapper.selectList(any())).thenReturn(List.of(eligible));
        lenient().when(orderMapper.update(any(), any())).thenReturn(1);

        int completed = service.autoCompleteEligibleOrders(2);

        assertEquals(1, completed);
        verify(orderMapper, times(1)).update(any(), any());
    }

    @Test
    void autoCompleteSkipsAnOrderWhoseStatusChangedConcurrently() {
        HolidaysOrder stale = new HolidaysOrder();
        stale.setId(2L);
        stale.setStatus(1);
        when(orderMapper.selectList(any())).thenReturn(List.of(stale));
        when(orderMapper.update(any(), any())).thenReturn(0);

        int completed = service.autoCompleteEligibleOrders(2);

        assertEquals(0, completed, "an order someone else already moved on must not be double-counted");
    }

    @Test
    void markCompletedRejectsAnOrderWhoseReturnDateHasNotPassedWithoutForce() {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(3L);
        order.setStatus(1);
        order.setReturnDate(LocalDate.now().plusDays(5));
        when(orderMapper.selectById(3L)).thenReturn(order);

        assertThrows(ServiceException.class, () -> service.markCompleted(3L, false));
    }

    @Test
    void markCompletedAllowsAnEarlyCompletionWhenForced() {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(4L);
        order.setStatus(1);
        order.setReturnDate(LocalDate.now().plusDays(5));
        when(orderMapper.selectById(4L)).thenReturn(order);
        when(orderMapper.update(any(), any())).thenReturn(1);

        assertEquals(true, service.markCompleted(4L, true));
    }

    @Test
    void markCompletedAllowsCompletionOnceTheReturnDateHasPassed() {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(5L);
        order.setStatus(1);
        order.setReturnDate(LocalDate.now().minusDays(1));
        when(orderMapper.selectById(5L)).thenReturn(order);
        when(orderMapper.update(any(), any())).thenReturn(1);

        assertEquals(true, service.markCompleted(5L, false));
    }
}
