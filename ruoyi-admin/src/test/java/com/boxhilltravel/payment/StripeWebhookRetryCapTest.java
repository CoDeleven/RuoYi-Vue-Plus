package com.boxhilltravel.payment;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.boxhilltravel.core.domain.StripeWebhookEvent;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.StripeWebhookEventMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.core.service.TeamNotificationService;
import com.boxhilltravel.payment.config.StripeProperties;
import com.boxhilltravel.payment.constant.WebhookStatus;
import com.boxhilltravel.payment.service.StripeCurrencyResolver;
import com.boxhilltravel.payment.service.StripePaymentService;
import com.boxhilltravel.payment.service.StripeRefundService;
import com.boxhilltravel.payment.service.StripeWebhookService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #152 B8: a permanently-broken webhook event must stop retrying after a fixed number of
 * attempts and alert the team, instead of being retried by the recovery scan forever. */
@Tag("dev")
class StripeWebhookRetryCapTest {

    private StripeWebhookEventMapper eventMapper;
    private TeamNotificationService teamNotificationService;
    private StripeWebhookService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        eventMapper = mock(StripeWebhookEventMapper.class);
        teamNotificationService = mock(TeamNotificationService.class);
        Clock clock = Clock.systemDefaultZone();
        StripeWebhookService failing = mock(StripeWebhookService.class);
        when(failing.processEvent(1L)).thenThrow(new RuntimeException("boom"));
        ObjectProvider<StripeWebhookService> selfProvider = mock(ObjectProvider.class);
        when(selfProvider.getObject()).thenReturn(failing);
        service = new StripeWebhookService(new StripeProperties(), selfProvider, mock(StripePaymentService.class),
            mock(StripeCurrencyResolver.class), mock(StripeRefundService.class), eventMapper,
            mock(HolidaysOrderMapper.class), mock(HolidaysOrderPaymentMapper.class),
            mock(ApplicationEventPublisher.class), clock, teamNotificationService, mock(OrderEventRecorder.class));
    }

    private StripeWebhookEvent eventWithAttempts(int attempts) {
        StripeWebhookEvent event = new StripeWebhookEvent();
        event.setId(1L);
        event.setEventId("evt_1");
        event.setEventType("checkout.session.completed");
        event.setAttempts(attempts);
        return event;
    }

    @Test
    void retriesNormallyBelowTheAttemptCap() {
        when(eventMapper.selectById(1L)).thenReturn(eventWithAttempts(3));

        service.processAcceptedEvent(1L);

        LambdaUpdateWrapper<StripeWebhookEvent> update = captureUpdate();
        assertTrue(update.getParamNameValuePairs().containsValue(WebhookStatus.FAILED));
        assertFalse(update.getParamNameValuePairs().containsValue(WebhookStatus.DEAD));
        verify(teamNotificationService, org.mockito.Mockito.never()).notifyTeam(anyString(), anyString(), isNull());
    }

    @Test
    void givesUpAndNotifiesTheTeamOnceTheCapIsReached() {
        when(eventMapper.selectById(1L)).thenReturn(eventWithAttempts(9));

        service.processAcceptedEvent(1L);

        LambdaUpdateWrapper<StripeWebhookEvent> update = captureUpdate();
        assertFalse(update.getParamNameValuePairs().containsValue(WebhookStatus.FAILED));
        assertTrue(update.getParamNameValuePairs().containsValue(WebhookStatus.DEAD));
        verify(teamNotificationService).notifyTeam(anyString(), anyString(), isNull());
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<StripeWebhookEvent> captureUpdate() {
        org.mockito.ArgumentCaptor<Wrapper<StripeWebhookEvent>> captor = org.mockito.ArgumentCaptor.forClass(Wrapper.class);
        verify(eventMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<StripeWebhookEvent>) captor.getValue();
    }
}
