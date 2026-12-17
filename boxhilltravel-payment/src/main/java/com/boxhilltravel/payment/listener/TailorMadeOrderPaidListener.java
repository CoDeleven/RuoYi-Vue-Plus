package com.boxhilltravel.payment.listener;

import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.payment.event.OrderPaidEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Marks a tailor-made enquiry Won once its converted order's first payment clears (#142). Kept
 * separate from {@link OrderPaidEventListener} (which only emails the team) since this is a
 * no-op for the vast majority of orders that have no linked enquiry at all.
 */
@RequiredArgsConstructor
@Component
public class TailorMadeOrderPaidListener {

    private final EnquiryEventRecorder enquiryEventRecorder;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleOrderPaid(OrderPaidEvent event) {
        if (event == null || event.orderId() == null) {
            return;
        }
        enquiryEventRecorder.markLinkedEnquiryWon(event.orderId());
    }

}
