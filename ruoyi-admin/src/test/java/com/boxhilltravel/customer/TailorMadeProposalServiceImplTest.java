package com.boxhilltravel.customer;

import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.constant.TmProposalStatus;
import com.boxhilltravel.core.constant.TmProposalVersionStatus;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysDestination;
import com.boxhilltravel.core.domain.HolidaysTmProposal;
import com.boxhilltravel.core.domain.HolidaysTmProposalVersion;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysDestinationMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalDayMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalVersionMapper;
import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.core.util.TailorMadeDepositCalculator;
import com.boxhilltravel.customer.domain.bo.AcceptProposalBo;
import com.boxhilltravel.customer.domain.bo.RequestProposalChangesBo;
import com.boxhilltravel.customer.domain.vo.AcceptProposalResultVo;
import com.boxhilltravel.customer.domain.vo.CustomerProposalVo;
import com.boxhilltravel.customer.service.impl.TailorMadeProposalServiceImpl;
import com.boxhilltravel.payment.service.TailorMadeProposalAcceptService;
import org.dromara.common.core.constant.HttpStatus;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.satoken.utils.LoginHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #142 Step 2.4: the customer only ever sees their own proposals - anyone else's, or one that
 * does not exist, must look identical (404, not 403). */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class TailorMadeProposalServiceImplTest {

    @Mock
    private HolidaysTmProposalMapper proposalMapper;
    @Mock
    private HolidaysTmProposalVersionMapper versionMapper;
    @Mock
    private HolidaysTmProposalDayMapper dayMapper;
    @Mock
    private CustomerContactUsMapper contactUsMapper;
    @Mock
    private HolidaysOrderMapper orderMapper;
    @Mock
    private HolidaysDestinationMapper destinationMapper;
    @Mock
    private EnquiryEventRecorder eventRecorder;
    @Mock
    private TailorMadeProposalAcceptService acceptService;
    @Mock
    private MailProperties mailProperties;

    private TailorMadeProposalServiceImpl service;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        NotifyProperties notifyProperties = new NotifyProperties();
        lenient().when(mailProperties.getEnabled()).thenReturn(false);
        service = new TailorMadeProposalServiceImpl(proposalMapper, versionMapper, dayMapper, contactUsMapper,
            orderMapper, destinationMapper, eventRecorder, acceptService, notifyProperties, mailProperties);
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(55L);
        lenient().when(acceptService.calculatePayment(any()))
            .thenReturn(new TailorMadeDepositCalculator.Result(false, null, null, null));
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    private HolidaysTmProposal proposalOwnedBy(Long customerUserId) {
        HolidaysTmProposal proposal = new HolidaysTmProposal();
        proposal.setId(1L);
        proposal.setProposalNo("TM2612090001");
        proposal.setEnquiryId(42L);
        proposal.setCustomerUserId(customerUserId);
        proposal.setStatus(TmProposalStatus.SENT);
        proposal.setCurrentVersionId(10L);
        when(proposalMapper.selectOne(any())).thenReturn(proposal);
        return proposal;
    }

    private HolidaysTmProposalVersion sentVersion() {
        HolidaysTmProposalVersion version = new HolidaysTmProposalVersion();
        version.setId(10L);
        version.setProposalId(1L);
        version.setVersionNo(1);
        version.setStatus(TmProposalVersionStatus.SENT);
        version.setStartDate(LocalDate.now().plusDays(90));
        version.setAdults(2);
        version.setChildren(0);
        version.setTotalPrice(new BigDecimal("9800.00"));
        version.setNonRefundableAmount(BigDecimal.ZERO);
        version.setValidUntil(LocalDateTime.now().plusDays(10));
        return version;
    }

    @Test
    void getByProposalNoReturnsNotFoundForAnotherCustomersProposal() {
        proposalOwnedBy(999L);
        when(contactUsMapper.selectOne(any())).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.getByProposalNo("TM2612090001"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getCode());
    }

    @Test
    void getByProposalNoReturnsNotFoundWhenTheProposalDoesNotExist() {
        when(proposalMapper.selectOne(any())).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.getByProposalNo("TM-NOPE"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getCode());
    }

    @Test
    void getByProposalNoReturnsTheCurrentVersionForTheOwningCustomer() {
        proposalOwnedBy(55L);
        when(versionMapper.selectById(10L)).thenReturn(sentVersion());
        when(dayMapper.selectList(any())).thenReturn(java.util.List.of());
        when(versionMapper.selectList(any())).thenReturn(java.util.List.of(sentVersion()));

        CustomerProposalVo vo = service.getByProposalNo("TM2612090001");

        assertEquals("TM2612090001", vo.getProposalNo());
        assertEquals(1, vo.getVersion().getVersionNo());
    }

    @Test
    void acceptRefusesAProposalThatBelongsToAnotherCustomer() {
        proposalOwnedBy(999L);
        when(contactUsMapper.selectOne(any())).thenReturn(null);
        AcceptProposalBo bo = new AcceptProposalBo();
        bo.setVersionNo(1);
        bo.setTermsAccepted(true);
        bo.setPaymentPlan("FULL");

        assertThrows(ServiceException.class, () -> service.accept("TM2612090001", bo, "1.2.3.4"));
        verify(acceptService, never()).accept(any(), any(), any(), any(), any(), any());
    }

    @Test
    void acceptDelegatesToTheSharedAcceptServiceForTheOwningCustomer() {
        proposalOwnedBy(55L);
        when(acceptService.accept(1L, 1, "FULL", 55L, "1.2.3.4", null))
            .thenReturn(new TailorMadeProposalAcceptService.AcceptResult(300L, "BH-NEW300"));
        AcceptProposalBo bo = new AcceptProposalBo();
        bo.setVersionNo(1);
        bo.setTermsAccepted(true);
        bo.setPaymentPlan("FULL");

        AcceptProposalResultVo result = service.accept("TM2612090001", bo, "1.2.3.4");

        assertEquals(300L, result.getOrderId());
        assertEquals("BH-NEW300", result.getOrderNo());
    }

    @Test
    void getByAccessTokenReturnsNotFoundWhenTheProposalDoesNotExist() {
        when(proposalMapper.selectOne(any())).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
            () -> service.getByAccessToken("TM-NOPE", "any-token", null));
        assertEquals(HttpStatus.NOT_FOUND, ex.getCode());
    }

    @Test
    void getByAccessTokenReturnsNotFoundForAWrongToken() {
        HolidaysTmProposal proposal = proposalOwnedBy(55L);
        proposal.setAccessToken("correct-token");

        ServiceException ex = assertThrows(ServiceException.class,
            () -> service.getByAccessToken("TM2612090001", "wrong-token", null));
        assertEquals(HttpStatus.NOT_FOUND, ex.getCode());
    }

    @Test
    void getByAccessTokenReturnsTheCurrentVersionForACorrectToken() {
        HolidaysTmProposal proposal = proposalOwnedBy(55L);
        proposal.setAccessToken("correct-token");
        when(versionMapper.selectById(10L)).thenReturn(sentVersion());
        when(dayMapper.selectList(any())).thenReturn(java.util.List.of());
        when(versionMapper.selectList(any())).thenReturn(java.util.List.of(sentVersion()));

        CustomerProposalVo vo = service.getByAccessToken("TM2612090001", "correct-token", null);

        assertEquals("TM2612090001", vo.getProposalNo());
        assertEquals(1, vo.getVersion().getVersionNo());
    }

    @Test
    void getByAccessTokenReturnsNotFoundForADraftVersionNumber() {
        HolidaysTmProposal proposal = proposalOwnedBy(55L);
        proposal.setAccessToken("correct-token");
        HolidaysTmProposalVersion draft = sentVersion();
        draft.setStatus(TmProposalVersionStatus.DRAFT);
        when(versionMapper.selectOne(any())).thenReturn(draft);

        ServiceException ex = assertThrows(ServiceException.class,
            () -> service.getByAccessToken("TM2612090001", "correct-token", 2));
        assertEquals(HttpStatus.NOT_FOUND, ex.getCode());
    }

    @Test
    void requestChangesRefusesWhenTheVersionIsNotCurrentlySent() {
        proposalOwnedBy(55L);
        HolidaysTmProposalVersion accepted = sentVersion();
        accepted.setStatus(TmProposalVersionStatus.ACCEPTED);
        when(versionMapper.selectOne(any())).thenReturn(accepted);

        RequestProposalChangesBo bo = new RequestProposalChangesBo();
        bo.setVersionNo(1);
        bo.setMessage("Please add a day in Kyoto");

        assertThrows(ServiceException.class, () -> service.requestChanges("TM2612090001", bo));
        verify(proposalMapper, never()).updateById(any(HolidaysTmProposal.class));
    }

}
