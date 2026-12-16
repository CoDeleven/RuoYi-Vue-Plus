package com.boxhilltravel.core.service;

import com.boxhilltravel.core.domain.HolidaysOrderEvent;
import com.boxhilltravel.core.mapper.HolidaysOrderEventMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Writes an order's history (#134): every admin action and system/webhook status change calls
 * this instead of inserting into {@code holidays_order_event} directly, so the shape stays
 * consistent across every caller (manager, customer and payment modules).
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class OrderEventRecorder {

    private final HolidaysOrderEventMapper eventMapper;

    /** @param actorUserId null for a system/scheduler/webhook-triggered event */
    public void record(Long orderId, Integer statusFrom, Integer statusTo, String eventType, String note, Long actorUserId) {
        try {
            HolidaysOrderEvent event = new HolidaysOrderEvent();
            event.setOrderId(orderId);
            event.setStatusFrom(statusFrom);
            event.setStatusTo(statusTo);
            event.setEventType(eventType);
            event.setNote(note);
            event.setActorUserId(actorUserId);
            event.setCreateTime(LocalDateTime.now());
            eventMapper.insert(event);
        } catch (Exception ex) {
            // The history log is for staff visibility; it must never break the action it is
            // recording (an order status change, refund, etc.).
            log.error("Failed to record order event, orderId={}, eventType={}", orderId, eventType, ex);
        }
    }

    public void recordStatusChange(Long orderId, Integer statusFrom, Integer statusTo, String note, Long actorUserId) {
        record(orderId, statusFrom, statusTo, "STATUS_CHANGE", note, actorUserId);
    }

}
