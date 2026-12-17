package com.boxhilltravel.core.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.constant.EnquiryPipelineStatus;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysEnquiryNote;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysEnquiryNoteMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Writes an enquiry's activity log (#142): every pipeline status change, assignment, proposal
 * event and conversion calls this instead of inserting into {@code holidays_enquiry_note}
 * directly, so the shape stays consistent across every caller (manager and payment modules).
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class EnquiryEventRecorder {

    private static final int NOT_DELETED = 0;

    private final HolidaysEnquiryNoteMapper noteMapper;
    private final CustomerContactUsMapper contactUsMapper;
    private final HolidaysOrderMapper orderMapper;

    /** @param actorUserId null for a system/webhook-triggered event */
    public void record(Long enquiryId, String noteType, String content, String statusFrom, String statusTo, Long actorUserId) {
        try {
            HolidaysEnquiryNote note = new HolidaysEnquiryNote();
            note.setEnquiryId(enquiryId);
            note.setNoteType(noteType);
            note.setContent(content);
            note.setStatusFrom(statusFrom);
            note.setStatusTo(statusTo);
            note.setCreateBy(actorUserId);
            noteMapper.insert(note);
        } catch (Exception ex) {
            // The activity log is for staff visibility; it must never break the action it is
            // recording (a status change, an assignment, a conversion, etc.).
            log.error("Failed to record enquiry note, enquiryId={}, noteType={}", enquiryId, noteType, ex);
        }
    }

    /**
     * Marks the enquiry linked to a just-paid order WON (#142): called once the order's first
     * (deposit or full) payment clears. A no-op when the order has no linked enquiry, or when the
     * enquiry is already WON or has been marked LOST since conversion.
     */
    public void markLinkedEnquiryWon(Long orderId) {
        try {
            HolidaysOrder order = orderMapper.selectById(orderId);
            if (order == null || order.getEnquiryId() == null) {
                return;
            }
            CustomerContactUs enquiry = contactUsMapper.selectOne(Wrappers.lambdaQuery(CustomerContactUs.class)
                .eq(CustomerContactUs::getId, order.getEnquiryId())
                .eq(CustomerContactUs::getDeleted, NOT_DELETED));
            if (enquiry == null || EnquiryPipelineStatus.WON.name().equals(enquiry.getPipelineStatus())
                || EnquiryPipelineStatus.LOST.name().equals(enquiry.getPipelineStatus())) {
                return;
            }
            String from = enquiry.getPipelineStatus();
            contactUsMapper.update(null, Wrappers.lambdaUpdate(CustomerContactUs.class)
                .set(CustomerContactUs::getPipelineStatus, EnquiryPipelineStatus.WON.name())
                .set(CustomerContactUs::getUpdateTime, LocalDateTime.now())
                .eq(CustomerContactUs::getId, enquiry.getId()));
            record(enquiry.getId(), "SYSTEM", "Order " + order.getOrderNo() + " paid; enquiry marked Won",
                from, EnquiryPipelineStatus.WON.name(), null);
        } catch (Exception ex) {
            log.error("Failed to mark the linked enquiry Won for orderId={}", orderId, ex);
        }
    }

}
