package com.boxhilltravel.manager;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.constant.TravelerDetailsStatus;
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
import com.boxhilltravel.core.service.TeamNotificationService;
import com.boxhilltravel.manager.service.impl.HolidaysOrderServiceImpl;
import com.boxhilltravel.payment.service.StripePaymentService;
import com.boxhilltravel.payment.service.StripeRefundService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #79: reminder emails and the auto-lock scheduler. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class TravelerDetailsLockSchedulerLogicTest {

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
    private TeamNotificationService teamNotificationService;

    private HolidaysOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysOrder.class);
        service = new HolidaysOrderServiceImpl(orderMapper, travelerMapper, extraMapper, paymentMapper, refundMapper,
            eventMapper, departureMapper, tourMapper, eventRecorder, stripePaymentService, stripeRefundService, notifyProperties, mailProperties, teamNotificationService);
        lenient().when(mailProperties.getEnabled()).thenReturn(true);
        lenient().when(notifyProperties.getSiteUrl()).thenReturn("https://boxhilltravel.com");
    }

    private HolidaysOrder dueOrder(long id, LocalDate deadline) {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(id);
        order.setOrderNo("BH-TEST" + id);
        order.setContactEmail("customer@example.com");
        order.setTravelerStatus(TravelerDetailsStatus.PENDING_CONFIRMATION);
        order.setTravelerLockDeadline(deadline);
        return order;
    }

    private MailBuilder workingMailBuilder() {
        MailBuilder builder = mock(MailBuilder.class);
        lenient().when(builder.to(anyString())).thenReturn(builder);
        lenient().when(builder.subject(anyString())).thenReturn(builder);
        lenient().when(builder.html(anyString())).thenReturn(builder);
        return builder;
    }

    @Test
    void sendsAFirstReminderOnceForAnOrderWithinTheWindow() {
        when(orderMapper.selectList(any())).thenReturn(List.of(dueOrder(1L, LocalDate.now().plusDays(10))), List.of());

        MailBuilder builder = workingMailBuilder();
        try (MockedStatic<MailBuilder> mailBuilderStatic = mockStatic(MailBuilder.class)) {
            mailBuilderStatic.when(MailBuilder::of).thenReturn(builder);

            int sent = service.sendTravelerLockReminders(14, 7);

            assertEquals(1, sent);
        }
        verify(orderMapper).update(any(), any());
    }

    @Test
    void skipsAnOrderWithNoContactEmail() {
        HolidaysOrder order = dueOrder(1L, LocalDate.now().plusDays(10));
        order.setContactEmail(null);
        when(orderMapper.selectList(any())).thenReturn(List.of(order), List.of());

        int sent = service.sendTravelerLockReminders(14, 7);

        assertEquals(0, sent);
        verify(orderMapper, never()).update(any(), any());
    }

    @Test
    void autoLocksAnOverdueOrderAndNotifiesTheTeam() {
        HolidaysOrder order = dueOrder(2L, LocalDate.now().minusDays(1));
        when(orderMapper.selectList(any())).thenReturn(List.of(order));
        when(orderMapper.update(any(), any())).thenReturn(1);

        int locked = service.autoLockOverdueTravelerDetails();

        assertEquals(1, locked);
        verify(eventRecorder).record(eq(2L), isNull(), isNull(), eq("TRAVELER_DETAILS_AUTO_LOCKED"), any(), isNull());
        verify(teamNotificationService).notifyTeam(any(), any(), any());
    }

    @Test
    void autoLockDoesNotCountAnOrderSomeoneElseAlreadyConfirmed() {
        HolidaysOrder order = dueOrder(3L, LocalDate.now().minusDays(1));
        when(orderMapper.selectList(any())).thenReturn(List.of(order));
        when(orderMapper.update(any(), any())).thenReturn(0);

        int locked = service.autoLockOverdueTravelerDetails();

        assertEquals(0, locked);
        verify(teamNotificationService, never()).notifyTeam(any(), any(), any());
    }
}
