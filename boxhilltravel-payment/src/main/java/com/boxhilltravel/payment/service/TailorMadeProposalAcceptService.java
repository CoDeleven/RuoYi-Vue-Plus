package com.boxhilltravel.payment.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.config.DepositProperties;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.config.TailorMadeProperties;
import com.boxhilltravel.core.constant.EnquiryPipelineStatus;
import com.boxhilltravel.core.constant.TmProposalStatus;
import com.boxhilltravel.core.constant.TmProposalVersionStatus;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysTmProposal;
import com.boxhilltravel.core.domain.HolidaysTmProposalVersion;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalVersionMapper;
import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.core.util.TailorMadeDepositCalculator;
import com.boxhilltravel.payment.domain.TailorMadeOrderRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.dromara.system.domain.SysUser;
import org.dromara.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Accepts a sent tailor-made proposal version and turns it into an order (#142 Step 2.5): shared
 * by the customer's own online accept and the staff "customer accepted by phone/WhatsApp"
 * convert-to-order action, so the money math and idempotency rules can never drift between the
 * two paths. Lives alongside {@link TailorMadeOrderFactory} in {@code boxhilltravel-payment} for
 * the same reason - reachable from both {@code manager} and {@code customer}.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class TailorMadeProposalAcceptService {

    private final HolidaysTmProposalMapper proposalMapper;
    private final HolidaysTmProposalVersionMapper versionMapper;
    private final CustomerContactUsMapper contactUsMapper;
    private final HolidaysOrderMapper orderMapper;
    private final SysUserMapper userMapper;
    private final TailorMadeOrderFactory orderFactory;
    private final EnquiryEventRecorder enquiryEventRecorder;
    private final DepositProperties depositProperties;
    private final TailorMadeProperties tailorMadeProperties;
    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;

    public record AcceptResult(Long orderId, String orderNo) {
    }

    /**
     * @param acceptedByUserId the logged-in customer who clicked accept, or null when staff are
     *                         converting on the customer's behalf (phone/WhatsApp acceptance)
     * @param acceptedIp       the customer's IP, or null for a staff-side conversion
     * @param actorNote        appended to the system note; carries the staff note on a staff
     *                         conversion, or null for a direct customer accept
     */
    @Transactional(rollbackFor = Exception.class)
    public AcceptResult accept(Long proposalId, Integer expectedVersionNo, String paymentPlan,
                                Long acceptedByUserId, String acceptedIp, String actorNote) {
        // Lock the proposal row so two near-simultaneous accepts (a double click, or a customer
        // click racing a staff conversion) serialize instead of both creating an order.
        HolidaysTmProposal proposal = proposalMapper.selectOne(Wrappers.lambdaQuery(HolidaysTmProposal.class)
            .eq(HolidaysTmProposal::getId, proposalId)
            .last("FOR UPDATE"));
        if (proposal == null) {
            throw new ServiceException("Proposal not found");
        }

        // Idempotent: a second accept (double click, or a race) on an already-accepted proposal
        // returns the existing order rather than creating another one or erroring.
        if (TmProposalStatus.ACCEPTED.equals(proposal.getStatus()) && proposal.getOrderId() != null) {
            HolidaysOrder existing = orderMapper.selectById(proposal.getOrderId());
            if (existing != null) {
                return new AcceptResult(existing.getId(), existing.getOrderNo());
            }
        }
        if (TmProposalStatus.WITHDRAWN.equals(proposal.getStatus())) {
            throw new ServiceException("This proposal has been withdrawn");
        }
        if (proposal.getCurrentVersionId() == null) {
            throw new ServiceException("This proposal has not been sent yet");
        }

        HolidaysTmProposalVersion version = versionMapper.selectById(proposal.getCurrentVersionId());
        if (version == null) {
            throw new ServiceException("Proposal version not found");
        }
        if (expectedVersionNo != null && !expectedVersionNo.equals(version.getVersionNo())) {
            throw new ServiceException("This proposal has a newer version. Please refresh and review it again.");
        }
        if (!TmProposalVersionStatus.SENT.equals(version.getStatus())) {
            throw new ServiceException("This proposal version is no longer open for acceptance");
        }
        if (version.getValidUntil() != null && version.getValidUntil().isBefore(LocalDateTime.now())) {
            throw new ServiceException("This proposal has expired. Please ask for a new one.");
        }

        CustomerContactUs enquiry = contactUsMapper.selectOne(Wrappers.lambdaQuery(CustomerContactUs.class)
            .eq(CustomerContactUs::getId, proposal.getEnquiryId())
            .eq(CustomerContactUs::getDeleted, 0));
        if (enquiry == null) {
            throw new ServiceException("Enquiry not found");
        }
        SysUser customer = resolveCustomer(proposal, enquiry);

        LocalDateTime now = LocalDateTime.now();
        version.setStatus(TmProposalVersionStatus.ACCEPTED);
        version.setAcceptedTime(now);
        version.setAcceptedByUserId(acceptedByUserId);
        version.setAcceptedIp(acceptedIp);
        version.setTermsVersion("tm-" + LocalDate.now().getYear() + "-" + String.format("%02d", LocalDate.now().getMonthValue()));
        versionMapper.updateById(version);

        TailorMadeOrderRequest request = new TailorMadeOrderRequest();
        request.setEnquiryId(enquiry.getId());
        request.setProposalVersionId(version.getId());
        request.setCustomer(customer);
        request.setTourId(version.getBasedOnTourId());
        request.setTripTitle(proposal.getTitle());
        request.setStartDate(version.getStartDate());
        request.setEndDate(version.getEndDate());
        request.setTravelerCount(version.getAdults() + (version.getChildren() == null ? 0 : version.getChildren()));
        request.setCurrency(version.getCurrency());
        request.setTotalAmount(version.getTotalPrice());
        request.setNonRefundableAmount(version.getNonRefundableAmount());
        request.setPaymentPlanRequested(paymentPlan);
        // min(now + configured days, proposal valid_until): never later than the proposal would
        // have expired, even though it has just been accepted.
        LocalDateTime defaultDeadline = now.plusDays(tailorMadeProperties.getPaymentDeadlineDays());
        request.setPaymentDeadline(version.getValidUntil() != null && version.getValidUntil().isBefore(defaultDeadline)
            ? version.getValidUntil() : defaultDeadline);
        request.setContactName(StringUtils.defaultIfBlank(enquiry.getFullName(), customer.getNickName()));
        request.setContactEmail(StringUtils.defaultIfBlank(customer.getEmail(), enquiry.getEmailAddress()));
        request.setContactPhone(enquiry.getPhoneNumber());
        request.setRemark(actorNote);
        request.setTermsAccepted(true);

        TailorMadeOrderFactory.Result orderResult = orderFactory.createOrder(enquiry, request);

        proposal.setStatus(TmProposalStatus.ACCEPTED);
        proposal.setAcceptedVersionId(version.getId());
        proposal.setOrderId(orderResult.orderId());
        if (proposal.getCustomerUserId() == null) {
            proposal.setCustomerUserId(customer.getUserId());
        }
        proposalMapper.updateById(proposal);

        String note = acceptedByUserId != null
            ? "Proposal " + proposal.getProposalNo() + " v" + version.getVersionNo() + " accepted online"
            : "Proposal " + proposal.getProposalNo() + " v" + version.getVersionNo() + " accepted"
                + (StringUtils.isNotBlank(actorNote) ? " (" + actorNote + ")" : " by staff on the customer's behalf");
        enquiryEventRecorder.record(enquiry.getId(), "SYSTEM", note, null, null, acceptedByUserId);

        sendAcceptedEmails(enquiry, proposal, version, orderResult);

        return new AcceptResult(orderResult.orderId(), orderResult.orderNo());
    }

    private SysUser resolveCustomer(HolidaysTmProposal proposal, CustomerContactUs enquiry) {
        Long customerUserId = proposal.getCustomerUserId() != null ? proposal.getCustomerUserId() : enquiry.getCustomerUserId();
        if (customerUserId != null) {
            SysUser user = userMapper.selectById(customerUserId);
            if (user != null) {
                return user;
            }
        }
        throw new ServiceException("No customer account is linked to this proposal yet");
    }

    /** Server-computed payment preview shown on the customer proposal page (2.4): never trust the
     * client for this - same formula the order itself uses (1.6/#136). */
    public TailorMadeDepositCalculator.Result calculatePayment(HolidaysTmProposalVersion version) {
        BigDecimal perPerson = tailorMadeProperties.getDepositPerPerson() != null
            ? tailorMadeProperties.getDepositPerPerson() : depositProperties.getPerPersonAmount();
        int travelerCount = version.getAdults() + (version.getChildren() == null ? 0 : version.getChildren());
        return TailorMadeDepositCalculator.calculate(travelerCount, version.getTotalPrice(), version.getNonRefundableAmount(),
            perPerson, version.getStartDate(), LocalDate.now(), depositProperties.getBalanceDueDaysBeforeDeparture());
    }

    private void sendAcceptedEmails(CustomerContactUs enquiry, HolidaysTmProposal proposal,
                                     HolidaysTmProposalVersion version, TailorMadeOrderFactory.Result orderResult) {
        if (!Boolean.TRUE.equals(mailProperties.getEnabled())) {
            return;
        }
        String payLink = StringUtils.appendIfMissing(notifyProperties.getSiteUrl(), "/") + "account/orders/" + orderResult.orderId();
        String customerEmail = StringUtils.isNotBlank(enquiry.getEmailAddress()) ? enquiry.getEmailAddress() : null;
        if (customerEmail != null) {
            try {
                String html = "<p>Thanks for accepting your tailor-made trip <strong>" + HtmlUtils.htmlEscape(proposal.getTitle())
                    + "</strong> (version " + version.getVersionNo() + ").</p>"
                    + "<p>Order: <strong>" + HtmlUtils.htmlEscape(orderResult.orderNo()) + "</strong>.</p>"
                    + "<p>Next step: pay now to confirm your booking, then add traveller and passport details in My bookings.</p>"
                    + "<p><a href=\"" + payLink + "\">Pay now</a></p>"
                    + "<p>Best regards,<br>BoxHillTravel Team</p>";
                MailBuilder.of().to(customerEmail).subject("Accepted: " + proposal.getTitle() + " (" + orderResult.orderNo() + ")").html(html).send();
            } catch (Exception ex) {
                log.warn("Failed to send the proposal-accepted customer email, proposalId={}", proposal.getId(), ex);
            }
        }
        if (notifyProperties.isEnabled() && !notifyProperties.getEmail().isEmpty()) {
            try {
                String adminLink = StringUtils.appendIfMissing(notifyProperties.getAdminUrl(), "/") + "boxhilltravel_manager/enquiry/" + enquiry.getId();
                String html = "<p>Proposal <strong>" + HtmlUtils.htmlEscape(proposal.getProposalNo()) + "</strong> was accepted"
                    + (version.getAcceptedByUserId() != null ? " online" : " by staff") + ".</p>"
                    + "<p>Order: " + HtmlUtils.htmlEscape(orderResult.orderNo()) + "</p>"
                    + "<p><a href=\"" + adminLink + "\">View enquiry</a></p>";
                for (String to : notifyProperties.getEmail()) {
                    MailBuilder.of().to(to).subject("Tailor-made proposal accepted: " + proposal.getProposalNo()).html(html).send();
                }
            } catch (Exception ex) {
                log.warn("Failed to send the proposal-accepted team email, proposalId={}", proposal.getId(), ex);
            }
        }
    }

}
