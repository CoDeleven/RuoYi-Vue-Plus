package com.boxhilltravel.manager.service;

import com.boxhilltravel.core.domain.bo.CancellationQuoteBo;
import com.boxhilltravel.core.domain.bo.HolidaysOrderBo;
import com.boxhilltravel.core.domain.vo.CancellationQuoteVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderEventVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.boxhilltravel.manager.domain.bo.AddTravelerBo;
import com.boxhilltravel.manager.domain.bo.AdjustDatesBo;
import com.boxhilltravel.manager.domain.bo.ChangeDepartureBo;
import com.boxhilltravel.manager.domain.bo.OrderCancelBo;
import com.boxhilltravel.manager.domain.bo.RemoveTravelerBo;
import com.boxhilltravel.manager.domain.bo.RoomArrangementBo;
import com.boxhilltravel.manager.domain.bo.StaffTravelerEditBo;
import com.boxhilltravel.manager.domain.excel.HolidaysOrderExportVo;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;

import java.util.List;

/**
 * Order manager service.
 */
public interface IHolidaysOrderService {

    PageResult<HolidaysOrderVo> queryPageList(HolidaysOrderBo bo, PageQuery pageQuery);

    HolidaysOrderVo queryById(Long id);

    Boolean markCompleted(Long id);

    /** @param force skips the return-date-has-passed check (#152 B5). */
    Boolean markCompleted(Long id, boolean force);

    /** Completes paid/confirmed orders whose return date is more than {@code daysAfterReturn}
     * days ago, so reviews become possible without a manual click (#152 B5).
     *
     * @return how many orders were completed */
    int autoCompleteEligibleOrders(int daysAfterReturn);

    /**
     * Rows for the order CSV/Excel export, gated separately behind {@code boxhilltravel_manager:order:export}.
     * Capped defensively so a single export can't pull an unbounded number of rows.
     */
    List<HolidaysOrderExportVo> queryExportList(HolidaysOrderBo bo);

    /** Previews a cancellation charge/refund for this order (#158). Read-only: nothing is
     * charged, refunded or saved. */
    CancellationQuoteVo quoteCancellation(Long id, CancellationQuoteBo bo);

    /** Paid -> confirmed, then emails the customer a confirmation (#134). */
    Boolean confirm(Long id);

    /** Re-sends the confirmation email for an order that is already confirmed or completed. */
    Boolean resendConfirmation(Long id);

    /** Staff cancellation: releases the order's seats and optionally refunds the amount the
     * staff member confirms (#134). Never calculates the refund amount itself - see
     * {@link #quoteCancellation}. */
    Boolean cancel(Long id, OrderCancelBo bo);

    /** Staff edit of one traveller's details, same validation as the customer-facing booking
     * form (#134). */
    Boolean updateTraveler(Long id, Long travelerId, StaffTravelerEditBo bo);

    /** Internal note for staff only; never shown to the customer. */
    Boolean updateStaffRemark(Long id, String staffRemark);

    /** This order's history: every status change and staff edit, newest first (#134). */
    List<HolidaysOrderEventVo> listEvents(Long id);

    /** Staff unlock: moves traveller details back to PENDING_CONFIRMATION (or INCOMPLETE if
     * something is now missing) so the customer can self-edit again (#79). */
    Boolean unlockTravelerDetails(Long id);

    /** Staff lock: confirms traveller details on the customer's behalf, regardless of
     * completeness (#79). */
    Boolean lockTravelerDetails(Long id);

    /** Emails customers whose traveller-details lock deadline is within {@code firstReminderDays}
     * or {@code secondReminderDays} and who have not confirmed yet, at most once per reminder
     * (#79).
     *
     * @return how many reminder emails were sent */
    int sendTravelerLockReminders(int firstReminderDays, int secondReminderDays);

    /** Locks traveller details on any order whose deadline has passed without the customer
     * confirming, and notifies the team (#79).
     *
     * @return how many orders were auto-locked */
    int autoLockOverdueTravelerDetails();

    /** Re-sends the balance-payment link for a deposit-plan order whose balance is still owed. */
    Boolean resendBalanceLink(Long id);

    /** Creates or reuses a Stripe Checkout Session for an order on the customer's behalf, so
     * staff can paste the link into WhatsApp/email (#142 1.6); optionally also emails it. */
    com.boxhilltravel.payment.domain.vo.PaymentCheckoutVo createPaymentLink(Long id, boolean sendEmail);

    /** Emails customers on a deposit plan whose balance is due within {@code firstReminderDays},
     * {@code secondReminderDays}, or that reaches its due date today, at most once per reminder
     * stage (#136).
     *
     * @return how many reminder emails were sent */
    int sendBalanceReminders(int firstReminderDays, int secondReminderDays);

    /** Flags (never auto-cancels) any DEPOSIT_PAID order whose balance passed its due date
     * unpaid, and notifies the team (#136).
     *
     * @return how many orders were newly flagged */
    int flagOverdueBalances();

    /** Staff-only, free replacement of a traveller with a different person, logged distinctly
     * from an ordinary detail edit (#137 item 2). */
    Boolean replaceTraveler(Long id, Long travelerId, StaffTravelerEditBo bo);

    /** Moves the order to a different departure of the same tour: checks seats, moves the
     * reservation, and recomputes the price difference (free change, #137 item 3). */
    Boolean changeDeparture(Long id, ChangeDepartureBo bo);

    /** Adds a traveller to the order: checks seats, recomputes the price difference (free
     * change, #137 item 4). */
    Boolean addTraveler(Long id, AddTravelerBo bo);

    /** Removes a traveller from the order. This is a cancellation of that traveller's place, not
     * a free change, so the refund follows the existing cancellation policy (#137 item 4). */
    Boolean removeTraveler(Long id, Long travelerId, RemoveTravelerBo bo);

    /** Changes the order's single-room count and recomputes the supplement difference (free
     * change, #137 item 5). */
    Boolean changeRoomArrangement(Long id, RoomArrangementBo bo);

    /** Adjusts the order's departure/return dates without changing departure or tour - no seat or
     * price impact (free change, #137 item 6). */
    Boolean adjustDates(Long id, AdjustDatesBo bo);

    /** Server-side values the order list's balance filter needs, so the admin doesn't hard-code
     * its own copy of the due-soon window (#230). */
    com.boxhilltravel.manager.domain.vo.OrderFilterConfigVo getFilterConfig();

}
