package com.boxhilltravel.core.constant;

import org.dromara.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.boxhilltravel.core.constant.EnquiryPipelineStatus.ACCEPTED;
import static com.boxhilltravel.core.constant.EnquiryPipelineStatus.CONTACTED;
import static com.boxhilltravel.core.constant.EnquiryPipelineStatus.LOST;
import static com.boxhilltravel.core.constant.EnquiryPipelineStatus.NEW;
import static com.boxhilltravel.core.constant.EnquiryPipelineStatus.PROPOSAL_SENT;
import static com.boxhilltravel.core.constant.EnquiryPipelineStatus.WON;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** #142: the tailor-made enquiry pipeline's allowed status moves. */
@Tag("dev")
@Tag("prod")
class EnquiryPipelineStatusTest {

    @Test
    void allowsTheNormalForwardMoves() {
        assertDoesNotThrow(() -> EnquiryPipelineStatus.validateStaffMove(NEW, CONTACTED));
        assertDoesNotThrow(() -> EnquiryPipelineStatus.validateStaffMove(CONTACTED, PROPOSAL_SENT));
    }

    @Test
    void allowsMovingToLostFromAnyOpenState() {
        assertDoesNotThrow(() -> EnquiryPipelineStatus.validateStaffMove(NEW, LOST));
        assertDoesNotThrow(() -> EnquiryPipelineStatus.validateStaffMove(PROPOSAL_SENT, LOST));
    }

    @Test
    void onlyAllowsReopeningALostEnquiryToContacted() {
        assertDoesNotThrow(() -> EnquiryPipelineStatus.validateStaffMove(LOST, CONTACTED));
        assertThrows(ServiceException.class, () -> EnquiryPipelineStatus.validateStaffMove(LOST, PROPOSAL_SENT));
    }

    @Test
    void refusesSettingAcceptedOrWonDirectly() {
        assertThrows(ServiceException.class, () -> EnquiryPipelineStatus.validateStaffMove(NEW, ACCEPTED));
        assertThrows(ServiceException.class, () -> EnquiryPipelineStatus.validateStaffMove(NEW, WON));
    }

    @Test
    void refusesChangingAWonEnquiry() {
        assertThrows(ServiceException.class, () -> EnquiryPipelineStatus.validateStaffMove(WON, CONTACTED));
        assertThrows(ServiceException.class, () -> EnquiryPipelineStatus.validateStaffMove(WON, LOST));
    }

}
