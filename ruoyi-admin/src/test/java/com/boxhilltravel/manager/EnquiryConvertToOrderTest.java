package com.boxhilltravel.manager;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.config.DepositProperties;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.config.TailorMadeProperties;
import com.boxhilltravel.core.constant.OrderType;
import com.boxhilltravel.core.constant.PaymentPlan;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysEnquiryNoteMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.manager.domain.bo.ConvertEnquiryToOrderBo;
import com.boxhilltravel.manager.domain.vo.ConvertToOrderResultVo;
import com.boxhilltravel.manager.service.impl.EnquiryServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #142 Step 1: converting an enquiry straight into a priced, no-departure TAILOR_MADE order. */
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
    private HolidaysOrderPaymentMapper paymentMapper;
    @Mock
    private OrderEventRecorder orderEventRecorder;
    @Mock
    private SysUserMapper userMapper;
    @Mock
    private MailProperties mailProperties;

    private EnquiryServiceImpl service;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "test");
        TableInfoHelper.initTableInfo(assistant, CustomerContactUs.class);
        TableInfoHelper.initTableInfo(assistant, HolidaysOrder.class);

        DepositProperties depositProperties = new DepositProperties();
        TailorMadeProperties tailorMadeProperties = new TailorMadeProperties();
        NotifyProperties notifyProperties = new NotifyProperties();
        notifyProperties.setSiteUrl("https://boxhilltravel.com");
        lenient().when(mailProperties.getEnabled()).thenReturn(false);
        lenient().when(orderMapper.selectCount(any())).thenReturn(0L);

        service = new EnquiryServiceImpl(contactUsMapper, noteMapper, eventRecorder, tourMapper, orderMapper,
            paymentMapper, orderEventRecorder, userMapper, depositProperties, tailorMadeProperties, notifyProperties, mailProperties);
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
    void createsANoDepartureTailorMadeOrderWithAConfiguredPaymentDeadline() {
        enquiry();
        when(userMapper.selectOne(any())).thenReturn(customer());

        LocalDateTime before = LocalDateTime.now();
        ConvertToOrderResultVo result = service.convertToOrder(42L, fullPlanBo());
        LocalDateTime after = LocalDateTime.now();

        ArgumentCaptor<HolidaysOrder> captor = ArgumentCaptor.forClass(HolidaysOrder.class);
        verify(orderMapper).insert(captor.capture());
        HolidaysOrder order = captor.getValue();

        assertEquals(OrderType.TAILOR_MADE, order.getOrderType());
        assertNull(order.getDepartureId(), "a tailor-made order holds no seats");
        assertEquals(42L, order.getEnquiryId());
        assertEquals(PaymentPlan.FULL, order.getPaymentPlan());
        assertEquals(new BigDecimal("1200.00"), order.getNonRefundableAmount());
        assertNotNull(result.getOrderNo());
        assertEquals(order.getId(), result.getOrderId());

        // The payment deadline is days away, not the standard 30-minute checkout hold.
        assertTrue(order.getPaymentDeadline().isAfter(before.plusDays(6)));
        assertTrue(order.getPaymentDeadline().isBefore(after.plusDays(8)));

        verify(contactUsMapper).update(org.mockito.ArgumentMatchers.isNull(), any());
        verify(eventRecorder).record(org.mockito.ArgumentMatchers.eq(42L), org.mockito.ArgumentMatchers.eq("SYSTEM"),
            any(), any(), org.mockito.ArgumentMatchers.eq("ACCEPTED"), any());
    }

    @Test
    void offersAnEligibleDepositPlusNonRefundableItems() {
        enquiry();
        when(userMapper.selectOne(any())).thenReturn(customer());
        ConvertEnquiryToOrderBo bo = fullPlanBo();
        bo.setPaymentPlan("DEPOSIT");

        service.convertToOrder(42L, bo);

        ArgumentCaptor<HolidaysOrder> captor = ArgumentCaptor.forClass(HolidaysOrder.class);
        verify(orderMapper).insert(captor.capture());
        HolidaysOrder order = captor.getValue();

        assertEquals(PaymentPlan.DEPOSIT, order.getPaymentPlan());
        // 2 travellers x 500 default deposit + 1200 non-refundable = 2200
        assertEquals(new BigDecimal("2200.00"), order.getDepositAmount());
        assertEquals(new BigDecimal("7600.00"), order.getBalanceAmount());

        ArgumentCaptor<HolidaysOrderPayment> paymentCaptor = ArgumentCaptor.forClass(HolidaysOrderPayment.class);
        verify(paymentMapper).insert(paymentCaptor.capture());
        assertEquals(new BigDecimal("2200.00"), paymentCaptor.getValue().getAmount());
    }

    @Test
    void refusesADepositWhenTheTripStartsTooSoon() {
        enquiry();
        when(userMapper.selectOne(any())).thenReturn(customer());
        ConvertEnquiryToOrderBo bo = fullPlanBo();
        bo.setPaymentPlan("DEPOSIT");
        bo.setStartDate(TODAY.plusDays(10));
        bo.setEndDate(TODAY.plusDays(20));

        assertThrows(ServiceException.class, () -> service.convertToOrder(42L, bo));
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

    @Test
    void refusesConversionWhenTheEnquiryAlreadyHasALiveOrder() {
        CustomerContactUs enquiry = enquiry();
        enquiry.setOrderId(99L);
        HolidaysOrder existing = new HolidaysOrder();
        existing.setId(99L);
        existing.setOrderNo("BH-OLD123");
        existing.setStatus(0); // PENDING_PAYMENT, not cancelled
        when(orderMapper.selectById(99L)).thenReturn(existing);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.convertToOrder(42L, fullPlanBo()));
        assertTrue(ex.getMessage().contains("BH-OLD123"));
    }

    @Test
    void allowsReconversionWhenTheExistingOrderIsCancelled() {
        CustomerContactUs enquiry = enquiry();
        enquiry.setOrderId(99L);
        HolidaysOrder existing = new HolidaysOrder();
        existing.setId(99L);
        existing.setOrderNo("BH-OLD123");
        existing.setStatus(4); // CANCELLED
        when(orderMapper.selectById(99L)).thenReturn(existing);
        when(userMapper.selectOne(any())).thenReturn(customer());

        service.convertToOrder(42L, fullPlanBo());

        verify(orderMapper).insert(any(HolidaysOrder.class));
    }

}
