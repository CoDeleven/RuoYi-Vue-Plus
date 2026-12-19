package com.boxhilltravel.payment;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.config.DepositProperties;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.config.TailorMadeProperties;
import com.boxhilltravel.core.constant.OrderStatus;
import com.boxhilltravel.core.constant.OrderType;
import com.boxhilltravel.core.constant.PaymentPlan;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.EnquiryEventRecorder;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.payment.domain.TailorMadeOrderRequest;
import com.boxhilltravel.payment.service.TailorMadeOrderFactory;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.satoken.utils.LoginHelper;
import org.dromara.system.domain.SysUser;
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
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * #142: building a {@code TAILOR_MADE} order - no departure/seats, correct deposit/full math, and
 * the live-order guard - shared by the Step 1 staff conversion and the Step 2 customer accept.
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class TailorMadeOrderFactoryTest {

    private static final LocalDate TODAY = LocalDate.now();

    @Mock
    private HolidaysOrderMapper orderMapper;
    @Mock
    private HolidaysOrderPaymentMapper paymentMapper;
    @Mock
    private HolidaysTourMapper tourMapper;
    @Mock
    private CustomerContactUsMapper contactUsMapper;
    @Mock
    private OrderEventRecorder orderEventRecorder;
    @Mock
    private EnquiryEventRecorder enquiryEventRecorder;
    @Mock
    private MailProperties mailProperties;

    private TailorMadeOrderFactory factory;
    private MockedStatic<LoginHelper> loginHelper;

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

        factory = new TailorMadeOrderFactory(orderMapper, paymentMapper, tourMapper, contactUsMapper,
            orderEventRecorder, enquiryEventRecorder, depositProperties, tailorMadeProperties, notifyProperties, mailProperties);

        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(1L);
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    private CustomerContactUs enquiry() {
        CustomerContactUs enquiry = new CustomerContactUs();
        enquiry.setId(42L);
        enquiry.setPipelineStatus("CONTACTED");
        return enquiry;
    }

    private SysUser customer() {
        SysUser user = new SysUser();
        user.setUserId(55L);
        user.setUserName("jane");
        user.setEmail("jane@example.com");
        return user;
    }

    private TailorMadeOrderRequest fullPlanRequest() {
        TailorMadeOrderRequest request = new TailorMadeOrderRequest();
        request.setEnquiryId(42L);
        request.setCustomer(customer());
        request.setTripTitle("Japan tailor-made, 12 days");
        request.setStartDate(TODAY.plusDays(120));
        request.setEndDate(TODAY.plusDays(131));
        request.setTravelerCount(2);
        request.setCurrency("usd");
        request.setTotalAmount(new BigDecimal("9800.00"));
        request.setNonRefundableAmount(new BigDecimal("1200.00"));
        request.setPaymentPlanRequested("FULL");
        request.setPaymentDeadline(LocalDateTime.now().plusDays(7));
        request.setContactName("Jane Doe");
        request.setContactEmail("jane@example.com");
        request.setContactPhone("+61400000000");
        return request;
    }

    @Test
    void createsANoDepartureTailorMadeOrder() {
        CustomerContactUs enquiry = enquiry();

        TailorMadeOrderFactory.Result result = factory.createOrder(enquiry, fullPlanRequest());

        ArgumentCaptor<HolidaysOrder> captor = ArgumentCaptor.forClass(HolidaysOrder.class);
        verify(orderMapper).insert(captor.capture());
        HolidaysOrder order = captor.getValue();

        assertEquals(OrderType.TAILOR_MADE, order.getOrderType());
        assertNull(order.getDepartureId(), "a tailor-made order holds no seats");
        assertEquals(42L, order.getEnquiryId());
        assertEquals(PaymentPlan.FULL, order.getPaymentPlan());
        assertEquals(new BigDecimal("1200.00"), order.getNonRefundableAmount());
        assertEquals(order.getId(), result.orderId());

        verify(contactUsMapper).update(org.mockito.ArgumentMatchers.isNull(), any());
        verify(enquiryEventRecorder).record(org.mockito.ArgumentMatchers.eq(42L), org.mockito.ArgumentMatchers.eq("SYSTEM"),
            any(), any(), org.mockito.ArgumentMatchers.eq("ACCEPTED"), any());
    }

    @Test
    void offersAnEligibleDepositPlusNonRefundableItems() {
        TailorMadeOrderRequest request = fullPlanRequest();
        request.setPaymentPlanRequested("DEPOSIT");

        factory.createOrder(enquiry(), request);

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
        TailorMadeOrderRequest request = fullPlanRequest();
        request.setPaymentPlanRequested("DEPOSIT");
        request.setStartDate(TODAY.plusDays(10));
        request.setEndDate(TODAY.plusDays(20));

        assertThrows(ServiceException.class, () -> factory.createOrder(enquiry(), request));
    }

    @Test
    void refusesWhenTheEnquiryAlreadyHasALiveOrder() {
        CustomerContactUs enquiry = enquiry();
        enquiry.setOrderId(99L);
        HolidaysOrder existing = new HolidaysOrder();
        existing.setId(99L);
        existing.setOrderNo("BH-OLD123");
        existing.setStatus(OrderStatus.PENDING_PAYMENT.getCode());
        when(orderMapper.selectById(99L)).thenReturn(existing);

        ServiceException ex = assertThrows(ServiceException.class, () -> factory.createOrder(enquiry, fullPlanRequest()));
        assertTrue(ex.getMessage().contains("BH-OLD123"));
    }

    @Test
    void allowsReconversionWhenTheExistingOrderIsCancelled() {
        CustomerContactUs enquiry = enquiry();
        enquiry.setOrderId(99L);
        HolidaysOrder existing = new HolidaysOrder();
        existing.setId(99L);
        existing.setOrderNo("BH-OLD123");
        existing.setStatus(OrderStatus.CANCELLED.getCode());
        when(orderMapper.selectById(99L)).thenReturn(existing);

        factory.createOrder(enquiry, fullPlanRequest());

        verify(orderMapper).insert(any(HolidaysOrder.class));
    }

}
