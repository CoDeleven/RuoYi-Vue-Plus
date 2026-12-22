package com.boxhilltravel.manager;

import static org.junit.jupiter.api.Assertions.assertNull;

import com.boxhilltravel.core.config.DepositProperties;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.config.TailorMadeProperties;
import com.boxhilltravel.core.constant.TmProposalStatus;
import com.boxhilltravel.core.constant.TmProposalVersionStatus;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysTmProposal;
import com.boxhilltravel.core.domain.HolidaysTmProposalDay;
import com.boxhilltravel.core.domain.HolidaysTmProposalVersion;
import com.boxhilltravel.core.domain.TmProposalNonRefundableItem;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalDayMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalMapper;
import com.boxhilltravel.core.mapper.HolidaysTmProposalVersionMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryActivityMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.mapper.HolidaysTourServiceItemMapper;
import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.manager.domain.bo.SendProposalBo;
import com.boxhilltravel.manager.domain.bo.WithdrawProposalBo;
import com.boxhilltravel.manager.service.impl.TmProposalServiceImpl;
import com.boxhilltravel.payment.service.TailorMadeProposalAcceptService;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.satoken.utils.LoginHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #142 Step 2.2/2.3: proposal versioning - send validation, superseding the previous sent
 * version, and the new-version draft-reuse/deep-copy rules. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class TmProposalServiceImplTest {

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
    private HolidaysTourMapper tourMapper;
    @Mock
    private HolidaysTourItineraryMapper tourItineraryMapper;
    @Mock
    private HolidaysTourItineraryActivityMapper tourItineraryActivityMapper;
    @Mock
    private HolidaysTourServiceItemMapper tourServiceItemMapper;
    @Mock
    private EnquiryEventRecorder eventRecorder;
    @Mock
    private TailorMadeProposalAcceptService acceptService;
    @Mock
    private MailProperties mailProperties;

    private TmProposalServiceImpl service;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        DepositProperties depositProperties = new DepositProperties();
        TailorMadeProperties tailorMadeProperties = new TailorMadeProperties();
        NotifyProperties notifyProperties = new NotifyProperties();
        notifyProperties.setSiteUrl("https://boxhilltravel.com");
        lenient().when(mailProperties.getEnabled()).thenReturn(false);
        service = new TmProposalServiceImpl(proposalMapper, versionMapper, dayMapper, contactUsMapper, orderMapper,
            tourMapper, tourItineraryMapper, tourItineraryActivityMapper, tourServiceItemMapper, eventRecorder,
            acceptService, depositProperties, tailorMadeProperties, notifyProperties, mailProperties);
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(1L);
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    private HolidaysTmProposalVersion draftVersion() {
        HolidaysTmProposalVersion version = new HolidaysTmProposalVersion();
        version.setId(10L);
        version.setProposalId(1L);
        version.setVersionNo(1);
        version.setStatus(TmProposalVersionStatus.DRAFT);
        version.setStartDate(LocalDate.now().plusDays(90));
        version.setHotelLevel("SUPERIOR_4");
        version.setTotalPrice(new BigDecimal("9800.00"));
        version.setNonRefundableAmount(new BigDecimal("1200.00"));
        version.setNonRefundableItems(List.of(item("Non-refundable hotel", new BigDecimal("1200.00"))));
        return version;
    }

    private TmProposalNonRefundableItem item(String label, BigDecimal amount) {
        TmProposalNonRefundableItem item = new TmProposalNonRefundableItem();
        item.setLabel(label);
        item.setAmount(amount);
        return item;
    }

    private HolidaysTmProposal proposalFor(HolidaysTmProposalVersion version) {
        HolidaysTmProposal proposal = new HolidaysTmProposal();
        proposal.setId(version.getProposalId());
        proposal.setProposalNo("TM2612090001");
        proposal.setEnquiryId(42L);
        proposal.setStatus(TmProposalStatus.DRAFT);
        when(proposalMapper.selectById(version.getProposalId())).thenReturn(proposal);
        return proposal;
    }

    private CustomerContactUs enquiryWithEmail() {
        CustomerContactUs enquiry = new CustomerContactUs();
        enquiry.setId(42L);
        enquiry.setEmailAddress("jane@example.com");
        when(contactUsMapper.selectOne(any())).thenReturn(enquiry);
        return enquiry;
    }

    @Test
    void sendRefusesAVersionWithNoDays() {
        when(versionMapper.selectById(10L)).thenReturn(draftVersion());
        proposalFor(draftVersion());
        enquiryWithEmail();
        when(dayMapper.selectCount(any())).thenReturn(0L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.send(10L, new SendProposalBo()));
        assertTrue(ex.getMessage().toLowerCase().contains("day"));
    }

    @Test
    void sendRefusesWhenNonRefundableItemsDoNotMatchTheNonRefundableAmount() {
        HolidaysTmProposalVersion version = draftVersion();
        version.setNonRefundableItems(List.of(item("Hotel", new BigDecimal("500.00"))));
        when(versionMapper.selectById(10L)).thenReturn(version);
        proposalFor(version);
        enquiryWithEmail();
        when(dayMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.send(10L, new SendProposalBo()));
        assertTrue(ex.getMessage().toLowerCase().contains("non-refundable"));
    }

    @Test
    void sendMarksThePreviousSentVersionSupersededAndSetsTheCurrentVersion() {
        HolidaysTmProposalVersion newVersion = draftVersion();
        newVersion.setId(20L);
        newVersion.setVersionNo(2);
        when(versionMapper.selectById(20L)).thenReturn(newVersion);
        HolidaysTmProposal proposal = proposalFor(newVersion);
        enquiryWithEmail();
        when(dayMapper.selectCount(any())).thenReturn(2L);

        HolidaysTmProposalVersion previouslySent = new HolidaysTmProposalVersion();
        previouslySent.setId(10L);
        previouslySent.setStatus(TmProposalVersionStatus.SENT);
        when(versionMapper.selectOne(any())).thenReturn(previouslySent);

        SendProposalBo bo = new SendProposalBo();
        bo.setSendEmail(false);
        service.send(20L, bo);

        assertEquals(TmProposalVersionStatus.SUPERSEDED, previouslySent.getStatus());
        verify(versionMapper).updateById(previouslySent);
        assertEquals(TmProposalVersionStatus.SENT, newVersion.getStatus());
        assertEquals(TmProposalStatus.SENT, proposal.getStatus());
        assertEquals(20L, proposal.getCurrentVersionId());
    }

    @Test
    void createNewVersionReusesAnExistingDraftInsteadOfDuplicating() {
        HolidaysTmProposal proposal = new HolidaysTmProposal();
        proposal.setId(1L);
        when(proposalMapper.selectById(1L)).thenReturn(proposal);
        HolidaysTmProposalVersion existingDraft = draftVersion();
        when(versionMapper.selectList(any())).thenReturn(List.of(existingDraft));

        Long result = service.createNewVersion(1L);

        assertEquals(10L, result);
        verify(versionMapper, never()).insert(any(HolidaysTmProposalVersion.class));
    }

    @Test
    void createNewVersionDeepCopiesTheLatestSentVersionAndItsDays() {
        HolidaysTmProposal proposal = new HolidaysTmProposal();
        proposal.setId(1L);
        proposal.setProposalNo("TM2612090001");
        proposal.setEnquiryId(42L);
        when(proposalMapper.selectById(1L)).thenReturn(proposal);
        HolidaysTmProposalVersion sent = draftVersion();
        sent.setStatus(TmProposalVersionStatus.SENT);
        when(versionMapper.selectList(any())).thenReturn(List.of(sent));
        HolidaysTmProposalDay sourceDay = new HolidaysTmProposalDay();
        sourceDay.setVersionId(10L);
        sourceDay.setDayNumber(1);
        sourceDay.setTitle("Arrival");
        when(dayMapper.selectList(any())).thenReturn(List.of(sourceDay));

        service.createNewVersion(1L);

        ArgumentCaptor<HolidaysTmProposalVersion> versionCaptor = ArgumentCaptor.forClass(HolidaysTmProposalVersion.class);
        verify(versionMapper).insert(versionCaptor.capture());
        assertEquals(2, versionCaptor.getValue().getVersionNo());
        assertEquals(TmProposalVersionStatus.DRAFT, versionCaptor.getValue().getStatus());
        assertEquals(sent.getTotalPrice(), versionCaptor.getValue().getTotalPrice());

        ArgumentCaptor<HolidaysTmProposalDay> dayCaptor = ArgumentCaptor.forClass(HolidaysTmProposalDay.class);
        verify(dayMapper).insert(dayCaptor.capture());
        assertEquals("Arrival", dayCaptor.getValue().getTitle());
    }

    @Test
    void withdrawRefusesAnAlreadyAcceptedProposal() {
        HolidaysTmProposal proposal = new HolidaysTmProposal();
        proposal.setId(1L);
        proposal.setStatus(TmProposalStatus.ACCEPTED);
        when(proposalMapper.selectById(1L)).thenReturn(proposal);

        WithdrawProposalBo bo = new WithdrawProposalBo();
        bo.setNote("customer changed their mind");
        assertThrows(ServiceException.class, () -> service.withdraw(1L, bo));
        verify(proposalMapper, never()).updateById(any(HolidaysTmProposal.class));
    }

    @Test
    void withdrawRefusesAnAlreadyWithdrawnProposal() {
        HolidaysTmProposal proposal = new HolidaysTmProposal();
        proposal.setId(1L);
        proposal.setStatus(TmProposalStatus.WITHDRAWN);
        when(proposalMapper.selectById(1L)).thenReturn(proposal);

        WithdrawProposalBo bo = new WithdrawProposalBo();
        bo.setNote("already withdrawn");
        assertThrows(ServiceException.class, () -> service.withdraw(1L, bo));
    }


    @Test
    void listByEnquiryWorksForADraftProposalWithoutOrder() {
        com.baomidou.mybatisplus.core.MybatisConfiguration configuration = new com.baomidou.mybatisplus.core.MybatisConfiguration();
        org.apache.ibatis.builder.MapperBuilderAssistant assistant = new org.apache.ibatis.builder.MapperBuilderAssistant(configuration, "test");
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, com.boxhilltravel.core.domain.HolidaysTmProposal.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(assistant, HolidaysTmProposalVersion.class);
        com.boxhilltravel.core.domain.HolidaysTmProposal proposal = new com.boxhilltravel.core.domain.HolidaysTmProposal();
        proposal.setId(1L);
        proposal.setEnquiryId(5L);
        proposal.setTitle("Draft");
        proposal.setStatus("DRAFT");
        when(proposalMapper.selectList(any())).thenReturn(List.of(proposal));
        when(versionMapper.selectList(any())).thenReturn(List.of(draftVersion()));

        var result = service.listByEnquiry(5L);

        assertEquals(1, result.size());
        assertNull(result.get(0).getOrderNo());
        assertEquals(1, result.get(0).getVersions().size());
    }
}
