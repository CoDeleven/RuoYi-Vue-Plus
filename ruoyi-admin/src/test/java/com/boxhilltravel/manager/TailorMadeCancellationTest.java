package com.boxhilltravel.manager;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.constant.OrderType;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderPayment;
import com.boxhilltravel.core.domain.HolidaysOrderTraveler;
import com.boxhilltravel.core.domain.bo.CancellationQuoteBo;
import com.boxhilltravel.core.domain.vo.CancellationQuoteVo;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderEventMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderExtraMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderRefundMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderTravelerMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.core.service.TeamNotificationService;
import com.boxhilltravel.manager.domain.bo.RemoveTravelerBo;
import com.boxhilltravel.manager.service.impl.HolidaysOrderServiceImpl;
import com.boxhilltravel.payment.service.StripePaymentService;
import com.boxhilltravel.payment.service.StripeRefundService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.common.mail.config.properties.MailProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** #142: a tailor-made order is charged under the same standard cancellation band table as a
 * fixed tour (90+ days 5%, 60-89 10%, 30-59 20%, 15-29 50%, 0-14/no-show 100% - issue #142 comment,
 * 2026-12-10), plus whatever the accepted proposal marked non-refundable. This replaces the
 * earlier "not configured yet" refusal added before that policy was known. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class TailorMadeCancellationTest {

    @Mock
    private HolidaysOrderMapper orderMapper;
    @Mock
    private HolidaysOrderTravelerMapper travelerMapper;
    @Mock
    private HolidaysOrderExtraMapper extraMapper;
    @Mock
    private HolidaysOrderPaymentMapper paymentMapper;
    @Mock
    private HolidaysOrderRefundMapper refundMapper;
    @Mock
    private HolidaysOrderEventMapper eventMapper;
    @Mock
    private HolidaysDepartureMapper departureMapper;
    @Mock
    private HolidaysTourMapper tourMapper;
    @Mock
    private OrderEventRecorder eventRecorder;
    @Mock
    private StripePaymentService stripePaymentService;
    @Mock
    private StripeRefundService stripeRefundService;
    @Mock
    private com.boxhilltravel.core.config.NotifyProperties notifyProperties;
    @Mock
    private MailProperties mailProperties;
    @Mock
    private TeamNotificationService teamNotificationService;

    private HolidaysOrderServiceImpl service;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "test");
        TableInfoHelper.initTableInfo(assistant, HolidaysOrder.class);
        TableInfoHelper.initTableInfo(assistant, HolidaysOrderPayment.class);
        TableInfoHelper.initTableInfo(assistant, HolidaysOrderTraveler.class);
        TableInfoHelper.initTableInfo(assistant, HolidaysDeparture.class);
        service = new HolidaysOrderServiceImpl(orderMapper, travelerMapper, extraMapper, paymentMapper, refundMapper,
            eventMapper, departureMapper, tourMapper, eventRecorder, stripePaymentService, stripeRefundService,
            notifyProperties, mailProperties, teamNotificationService);
    }

    private HolidaysOrder tailorMadeOrder(LocalDate departureDate) {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(1L);
        order.setOrderNo("BHT0001");
        order.setStatus(1); // PAID
        order.setOrderType(OrderType.TAILOR_MADE);
        order.setDepartureId(null);
        order.setDepartureDate(departureDate);
        order.setTravelerCount(2);
        order.setSingleRooms(0);
        order.setUnitPrice(new BigDecimal("5000.00"));
        order.setSingleSupplement(BigDecimal.ZERO);
        order.setSingleSupplementAmount(BigDecimal.ZERO);
        order.setExtrasAmount(BigDecimal.ZERO);
        order.setTourAmount(new BigDecimal("10000.00"));
        order.setTotalAmount(new BigDecimal("10000.00"));
        order.setPaidAmount(new BigDecimal("10000.00"));
        order.setCurrency("AUD");
        order.setPolicyCode("STD-2026-12-10");
        return order;
    }

    private CancellationQuoteVo quote(HolidaysOrder order, LocalDate requestReceivedDate) {
        when(orderMapper.selectById(1L)).thenReturn(order);
        CancellationQuoteBo bo = new CancellationQuoteBo();
        bo.setCancellingTravelerCount(2);
        bo.setRequestReceivedDate(requestReceivedDate);
        return service.quoteCancellation(1L, bo);
    }

    @Test
    void ninetyPlusDaysChargesFivePercent() {
        LocalDate departure = LocalDate.of(2027, 6, 1);
        CancellationQuoteVo vo = quote(tailorMadeOrder(departure), departure.minusDays(91));
        assertEquals(5, vo.getBandPercent());
        assertEquals(new BigDecimal("500.00"), vo.getBandCharge());
    }

    @Test
    void sixtyToEightyNineDaysChargesTenPercent() {
        LocalDate departure = LocalDate.of(2027, 6, 1);
        CancellationQuoteVo vo = quote(tailorMadeOrder(departure), departure.minusDays(60));
        assertEquals(10, vo.getBandPercent());
        assertEquals(new BigDecimal("1000.00"), vo.getBandCharge());
    }

    @Test
    void thirtyToFiftyNineDaysChargesTwentyPercent() {
        LocalDate departure = LocalDate.of(2027, 6, 1);
        CancellationQuoteVo vo = quote(tailorMadeOrder(departure), departure.minusDays(30));
        assertEquals(20, vo.getBandPercent());
        assertEquals(new BigDecimal("2000.00"), vo.getBandCharge());
    }

    @Test
    void fifteenToTwentyNineDaysChargesFiftyPercent() {
        LocalDate departure = LocalDate.of(2027, 6, 1);
        CancellationQuoteVo vo = quote(tailorMadeOrder(departure), departure.minusDays(15));
        assertEquals(50, vo.getBandPercent());
        assertEquals(new BigDecimal("5000.00"), vo.getBandCharge());
    }

    @Test
    void zeroToFourteenDaysOrNoShowChargesEveryPercent() {
        LocalDate departure = LocalDate.of(2027, 6, 1);
        CancellationQuoteVo vo = quote(tailorMadeOrder(departure), departure.minusDays(1));
        assertEquals(100, vo.getBandPercent());
        assertEquals(new BigDecimal("10000.00"), vo.getBandCharge());
    }

    @Test
    void proposalNonRefundableAmountIsAddedOnTopOfTheBandChargeAndProratedPerTraveler() {
        LocalDate departure = LocalDate.of(2027, 6, 1);
        HolidaysOrder order = tailorMadeOrder(departure);
        order.setNonRefundableAmount(new BigDecimal("1000.00")); // whole-order lump sum, 2 travellers
        CancellationQuoteVo vo = quote(order, departure.minusDays(91)); // 5% band

        // 5% of 10000 = 500 band charge, plus both travellers' share of the 1000 non-refundable
        // amount (cancelling both of 2 travellers = the full 1000), charged in full, not banded.
        assertEquals(new BigDecimal("500.00"), vo.getBandCharge());
        assertEquals(new BigDecimal("1000.00"), vo.getNonRefundableTotal());
        assertEquals(new BigDecimal("1500.00"), vo.getTotalChargeBeforeCap());
    }

    @Test
    void anAdHocNonRefundableItemIsAdditiveToTheProposalAmountNotAReplacement() {
        LocalDate departure = LocalDate.of(2027, 6, 1);
        HolidaysOrder order = tailorMadeOrder(departure);
        order.setNonRefundableAmount(new BigDecimal("1000.00"));
        when(orderMapper.selectById(1L)).thenReturn(order);

        CancellationQuoteBo bo = new CancellationQuoteBo();
        bo.setCancellingTravelerCount(2);
        bo.setRequestReceivedDate(departure.minusDays(91));
        CancellationQuoteBo.NonRefundableItemBo flights = new CancellationQuoteBo.NonRefundableItemBo();
        flights.setLabel("Non-refundable flights");
        flights.setAmount(new BigDecimal("300.00"));
        bo.setNonRefundableItems(java.util.List.of(flights));

        CancellationQuoteVo vo = service.quoteCancellation(1L, bo);

        assertEquals(new BigDecimal("1300.00"), vo.getNonRefundableTotal());
    }

    @Test
    void removingATravelerFromATailorMadeOrderIsNoLongerRefused() {
        HolidaysOrder order = tailorMadeOrder(LocalDate.now().plusDays(400));
        order.setTravelerCount(2);
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);
        lenient().when(mailProperties.getEnabled()).thenReturn(false);
        HolidaysOrderTraveler traveler = new HolidaysOrderTraveler();
        traveler.setId(5L);
        traveler.setOrderId(1L);
        traveler.setTravelerNo(2);
        traveler.setFirstName("John");
        traveler.setLastName("Smith");
        when(travelerMapper.selectById(5L)).thenReturn(traveler);

        // No longer throws "Tailor-made cancellation terms are not configured yet".
        service.removeTraveler(1L, 5L, new RemoveTravelerBo());

        assertEquals(1, order.getTravelerCount());
    }
}
