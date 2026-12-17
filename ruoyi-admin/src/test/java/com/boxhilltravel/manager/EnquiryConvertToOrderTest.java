package com.boxhilltravel.manager;

import com.boxhilltravel.core.config.TailorMadeProperties;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysEnquiryNoteMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.manager.domain.bo.ConvertEnquiryToOrderBo;
import com.boxhilltravel.manager.domain.vo.ConvertToOrderResultVo;
import com.boxhilltravel.manager.service.ITmProposalService;
import com.boxhilltravel.manager.service.impl.EnquiryServiceImpl;
import com.boxhilltravel.payment.domain.TailorMadeOrderRequest;
import com.boxhilltravel.payment.service.TailorMadeOrderFactory;
import org.dromara.common.core.exception.ServiceException;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * #142 Step 1 + Step 2: {@link EnquiryServiceImpl#convertToOrder} resolves the customer and
 * delegates the actual order-building to {@link TailorMadeOrderFactory} (shared with the Step 2
 * customer-accept flow) - the money/seat/live-order logic itself is covered by
 * {@link com.boxhilltravel.payment.TailorMadeOrderFactoryTest}.
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class EnquiryConvertToOrderTest {

    private static final LocalDate TODAY = LocalDate.now();

    @Mock
    private CustomerContactUsMapper contactUsMapper;
    @Mock
    private HolidaysEnquiryNoteMapper noteMapper;
    @Mock
    private EnquiryEventRecorder eventRecorder;
    @Mock
    private HolidaysTourMapper tourMapper;
    @Mock
    private HolidaysOrderMapper orderMapper;
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private TailorMadeOrderFactory orderFactory;
    @Mock
    private ITmProposalService tmProposalService;

    private EnquiryServiceImpl service;

    @BeforeEach
    void setUp() {
        TailorMadeProperties tailorMadeProperties = new TailorMadeProperties();
        service = new EnquiryServiceImpl(contactUsMapper, noteMapper, eventRecorder, tourMapper, orderMapper,
            userMapper, tailorMadeProperties, orderFactory, tmProposalService);
    }

    private CustomerContactUs enquiry() {
        CustomerContactUs enquiry = new CustomerContactUs();
        enquiry.setId(42L);
        enquiry.setPipelineStatus("CONTACTED");
        when(contactUsMapper.selectOne(any())).thenReturn(enquiry);
        return enquiry;
    }

    private SysUser customer() {
        SysUser user = new SysUser();
        user.setUserId(55L);
        user.setUserName("jane");
        user.setEmail("jane@example.com");
        return user;
    }

    private ConvertEnquiryToOrderBo fullPlanBo() {
        ConvertEnquiryToOrderBo bo = new ConvertEnquiryToOrderBo();
        bo.setCustomerUserId(55L);
        bo.setTripTitle("Japan tailor-made, 12 days");
        bo.setStartDate(TODAY.plusDays(120));
        bo.setEndDate(TODAY.plusDays(131));
        bo.setTravelerCount(2);
        bo.setCurrency("usd");
        bo.setTotalAmount(new BigDecimal("9800.00"));
        bo.setNonRefundableAmount(new BigDecimal("1200.00"));
        bo.setPaymentPlan("FULL");
        bo.setContactName("Jane Doe");
        bo.setContactEmail("jane@example.com");
        bo.setContactPhone("+61400000000");
        return bo;
    }

    @Test
    void resolvesTheCustomerAndDelegatesToTheSharedOrderFactory() {
        enquiry();
        when(userMapper.selectOne(any())).thenReturn(customer());
        when(orderFactory.createOrder(any(), any())).thenReturn(new TailorMadeOrderFactory.Result(100L, "BH-NEW100"));

        ConvertToOrderResultVo result = service.convertToOrder(42L, fullPlanBo());

        ArgumentCaptor<TailorMadeOrderRequest> captor = ArgumentCaptor.forClass(TailorMadeOrderRequest.class);
        verify(orderFactory).createOrder(any(), captor.capture());
        TailorMadeOrderRequest request = captor.getValue();

        assertEquals(42L, request.getEnquiryId());
        assertEquals(55L, request.getCustomer().getUserId());
        assertEquals(new BigDecimal("9800.00"), request.getTotalAmount());
        assertEquals(new BigDecimal("1200.00"), request.getNonRefundableAmount());
        assertEquals("FULL", request.getPaymentPlanRequested());
        // A staff-typed conversion still needs the customer to accept terms at payment time.
        assertTrue(!request.isTermsAccepted());
        assertNull(request.getProposalVersionId(), "a Step 1 staff conversion is not based on a proposal version");

        assertEquals(100L, result.getOrderId());
        assertEquals("BH-NEW100", result.getOrderNo());
    }

    @Test
    void refusesConversionWithNoMatchingCustomerAccount() {
        enquiry();
        ConvertEnquiryToOrderBo bo = fullPlanBo();
        bo.setCustomerUserId(null);
        when(userMapper.selectOne(any())).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.convertToOrder(42L, bo));
        assertTrue(ex.getMessage().contains("No customer account found"));
    }

}
