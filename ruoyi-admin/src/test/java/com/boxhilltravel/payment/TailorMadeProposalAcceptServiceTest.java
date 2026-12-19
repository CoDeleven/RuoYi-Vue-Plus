package com.boxhilltravel.payment;

import com.boxhilltravel.core.config.DepositProperties;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.config.TailorMadeProperties;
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
import com.boxhilltravel.payment.domain.TailorMadeOrderRequest;
import com.boxhilltravel.payment.service.TailorMadeOrderFactory;
import com.boxhilltravel.payment.service.TailorMadeProposalAcceptService;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.system.domain.SysUser;
import org.dromara.system.mapper.SysUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * #142 Step 2.5: accepting a proposal must be idempotent (no double order on a double click or a
 * race with a staff conversion), must refuse a stale or expired version, and must build the order
 * through the same {@link TailorMadeOrderFactory} the Step 1 staff conversion uses.
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class TailorMadeProposalAcceptServiceTest {

    @Mock
    private HolidaysTmProposalMapper proposalMapper;
    @Mock
    private HolidaysTmProposalVersionMapper versionMapper;
    @Mock
    private CustomerContactUsMapper contactUsMapper;
    @Mock
    private HolidaysOrderMapper orderMapper;
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private TailorMadeOrderFactory orderFactory;
    @Mock
    private EnquiryEventRecorder enquiryEventRecorder;
    @Mock
    private MailProperties mailProperties;

    private TailorMadeProposalAcceptService service;

    @BeforeEach
    void setUp() {
        DepositProperties depositProperties = new DepositProperties();
        TailorMadeProperties tailorMadeProperties = new TailorMadeProperties();
        NotifyProperties notifyProperties = new NotifyProperties();
        lenient().when(mailProperties.getEnabled()).thenReturn(false);
        service = new TailorMadeProposalAcceptService(proposalMapper, versionMapper, contactUsMapper, orderMapper,
            userMapper, orderFactory, enquiryEventRecorder, depositProperties, tailorMadeProperties, notifyProperties, mailProperties);
    }

    private HolidaysTmProposal proposal() {
        HolidaysTmProposal proposal = new HolidaysTmProposal();
        proposal.setId(1L);
        proposal.setProposalNo("TM2612090001");
        proposal.setEnquiryId(42L);
        proposal.setCustomerUserId(55L);
        proposal.setTitle("Japan tailor-made");
        proposal.setStatus(TmProposalStatus.SENT);
        proposal.setCurrentVersionId(10L);
        return proposal;
    }

    private HolidaysTmProposalVersion sentVersion() {
        HolidaysTmProposalVersion version = new HolidaysTmProposalVersion();
        version.setId(10L);
        version.setProposalId(1L);
        version.setVersionNo(2);
        version.setStatus(TmProposalVersionStatus.SENT);
        version.setStartDate(LocalDate.now().plusDays(120));
        version.setEndDate(LocalDate.now().plusDays(131));
        version.setAdults(2);
        version.setChildren(0);
        version.setCurrency("USD");
        version.setTotalPrice(new BigDecimal("9800.00"));
        version.setNonRefundableAmount(new BigDecimal("1200.00"));
        version.setValidUntil(LocalDateTime.now().plusDays(10));
        return version;
    }

    @Test
    void acceptIsIdempotentOnAnAlreadyAcceptedProposal() {
        HolidaysTmProposal proposal = proposal();
        proposal.setStatus(TmProposalStatus.ACCEPTED);
        proposal.setOrderId(200L);
        when(proposalMapper.selectOne(any())).thenReturn(proposal);
        HolidaysOrder existingOrder = new HolidaysOrder();
        existingOrder.setId(200L);
        existingOrder.setOrderNo("BH-EXIST200");
        when(orderMapper.selectById(200L)).thenReturn(existingOrder);

        TailorMadeProposalAcceptService.AcceptResult result = service.accept(1L, 2, "FULL", 55L, "1.2.3.4", null);

        assertEquals(200L, result.orderId());
        assertEquals("BH-EXIST200", result.orderNo());
        verify(orderFactory, never()).createOrder(any(), any());
    }

    @Test
    void refusesAcceptOnAWithdrawnProposal() {
        HolidaysTmProposal proposal = proposal();
        proposal.setStatus(TmProposalStatus.WITHDRAWN);
        when(proposalMapper.selectOne(any())).thenReturn(proposal);

        assertThrows(ServiceException.class, () -> service.accept(1L, 2, "FULL", 55L, "1.2.3.4", null));
        verify(orderFactory, never()).createOrder(any(), any());
    }

    @Test
    void refusesAcceptWhenTheVersionNumberIsStale() {
        when(proposalMapper.selectOne(any())).thenReturn(proposal());
        when(versionMapper.selectById(10L)).thenReturn(sentVersion());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.accept(1L, 1, "FULL", 55L, "1.2.3.4", null));
        assertTrue(ex.getMessage().toLowerCase().contains("newer version"));
        verify(orderFactory, never()).createOrder(any(), any());
    }

    @Test
    void refusesAcceptOnAnExpiredVersion() {
        when(proposalMapper.selectOne(any())).thenReturn(proposal());
        HolidaysTmProposalVersion version = sentVersion();
        version.setValidUntil(LocalDateTime.now().minusDays(1));
        when(versionMapper.selectById(10L)).thenReturn(version);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.accept(1L, 2, "FULL", 55L, "1.2.3.4", null));
        assertTrue(ex.getMessage().toLowerCase().contains("expired"));
        verify(orderFactory, never()).createOrder(any(), any());
    }

    @Test
    void acceptCreatesTheOrderAndMarksTheProposalAccepted() {
        HolidaysTmProposal proposal = proposal();
        when(proposalMapper.selectOne(any())).thenReturn(proposal);
        HolidaysTmProposalVersion version = sentVersion();
        when(versionMapper.selectById(10L)).thenReturn(version);
        CustomerContactUs enquiry = new CustomerContactUs();
        enquiry.setId(42L);
        enquiry.setFullName("Jane Doe");
        enquiry.setEmailAddress("jane@example.com");
        when(contactUsMapper.selectOne(any())).thenReturn(enquiry);
        SysUser customer = new SysUser();
        customer.setUserId(55L);
        customer.setEmail("jane@example.com");
        when(userMapper.selectById(55L)).thenReturn(customer);
        when(orderFactory.createOrder(any(), any())).thenReturn(new TailorMadeOrderFactory.Result(300L, "BH-NEW300"));

        TailorMadeProposalAcceptService.AcceptResult result = service.accept(1L, 2, "DEPOSIT", 55L, "1.2.3.4", null);

        assertEquals(300L, result.orderId());
        assertEquals("BH-NEW300", result.orderNo());
        assertEquals(TmProposalVersionStatus.ACCEPTED, version.getStatus());
        assertEquals(55L, version.getAcceptedByUserId());
        assertEquals("1.2.3.4", version.getAcceptedIp());

        ArgumentCaptor<HolidaysTmProposal> proposalCaptor = ArgumentCaptor.forClass(HolidaysTmProposal.class);
        verify(proposalMapper).updateById(proposalCaptor.capture());
        assertEquals(TmProposalStatus.ACCEPTED, proposalCaptor.getValue().getStatus());
        assertEquals(10L, proposalCaptor.getValue().getAcceptedVersionId());
        assertEquals(300L, proposalCaptor.getValue().getOrderId());

        ArgumentCaptor<TailorMadeOrderRequest> requestCaptor = ArgumentCaptor.forClass(TailorMadeOrderRequest.class);
        verify(orderFactory).createOrder(any(), requestCaptor.capture());
        TailorMadeOrderRequest request = requestCaptor.getValue();
        assertEquals(10L, request.getProposalVersionId());
        assertEquals(2, request.getTravelerCount());
        assertEquals("DEPOSIT", request.getPaymentPlanRequested());
        assertTrue(request.isTermsAccepted());
    }

}
