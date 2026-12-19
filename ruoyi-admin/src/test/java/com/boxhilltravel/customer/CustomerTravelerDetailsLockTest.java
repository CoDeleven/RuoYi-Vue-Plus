package com.boxhilltravel.customer;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.constant.TravelerDetailsStatus;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.HolidaysOrderTraveler;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderTravelerMapper;
import com.boxhilltravel.core.service.OrderEventRecorder;
import com.boxhilltravel.customer.domain.bo.CustomerTravelerPassportBo;
import com.boxhilltravel.customer.service.impl.CheckoutServiceImpl;
import com.boxhilltravel.customer.service.impl.CustomerOrderServiceImpl;
import com.boxhilltravel.payment.service.StripePaymentService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.satoken.utils.LoginHelper;
import org.dromara.system.service.ISysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #79: the customer confirms traveller details (locking them), and an already-locked order
 * rejects further self-edits. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class CustomerTravelerDetailsLockTest {

    @Mock
    private HolidaysOrderMapper orderMapper;
    @Mock
    private HolidaysOrderTravelerMapper travelerMapper;
    @Mock
    private OrderEventRecorder eventRecorder;
    @Mock
    private MailProperties mailProperties;
    @Mock
    private NotifyProperties notifyProperties;

    private CustomerOrderServiceImpl service;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysOrder.class);
        service = new CustomerOrderServiceImpl(mock(CheckoutServiceImpl.class), mock(ISysUserService.class),
            orderMapper, travelerMapper, eventRecorder, null, null, null, null, null, null,
            mock(StripePaymentService.class), null, notifyProperties, mailProperties, null);
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(55L);
        lenient().when(mailProperties.getEnabled()).thenReturn(false);
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
    }

    private HolidaysOrder order(long id, String travelerStatus, LocalDate returnDate) {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(id);
        order.setStatus(1);
        order.setReturnDate(returnDate);
        order.setTravelerStatus(travelerStatus);
        order.setOrderNo("BH-TEST" + id);
        return order;
    }

    private HolidaysOrderTraveler completeTraveler(int no, LocalDate returnDate) {
        HolidaysOrderTraveler traveler = new HolidaysOrderTraveler();
        traveler.setId((long) no);
        traveler.setTravelerNo(no);
        traveler.setFirstName("Jane");
        traveler.setLastName("Doe");
        traveler.setPassportNumber("PA1234567");
        traveler.setPassportExpiryDate(returnDate.plusMonths(7));
        return traveler;
    }

    @Test
    void confirmLocksAnOrderWithCompleteValidTravelers() {
        LocalDate returnDate = LocalDate.now().plusMonths(3);
        when(orderMapper.selectOne(any())).thenReturn(order(1L, TravelerDetailsStatus.PENDING_CONFIRMATION, returnDate));
        when(travelerMapper.selectList(any())).thenReturn(List.of(completeTraveler(1, returnDate)));

        assertEquals(true, service.confirmTravelerDetails(1L));

        verify(orderMapper).update(any(), any());
        verify(eventRecorder).record(eq(1L), isNull(), isNull(), eq("TRAVELER_DETAILS_CONFIRMED"), any(), eq(55L));
    }

    @Test
    void confirmRejectsAnIncompleteTraveler() {
        LocalDate returnDate = LocalDate.now().plusMonths(3);
        when(orderMapper.selectOne(any())).thenReturn(order(1L, TravelerDetailsStatus.INCOMPLETE, returnDate));
        HolidaysOrderTraveler incomplete = new HolidaysOrderTraveler();
        incomplete.setTravelerNo(1);
        when(travelerMapper.selectList(any())).thenReturn(List.of(incomplete));

        assertThrows(ServiceException.class, () -> service.confirmTravelerDetails(1L));
    }

    @Test
    void confirmRejectsAPassportNotValidSixMonthsAfterReturn() {
        LocalDate returnDate = LocalDate.now().plusMonths(3);
        when(orderMapper.selectOne(any())).thenReturn(order(1L, TravelerDetailsStatus.PENDING_CONFIRMATION, returnDate));
        HolidaysOrderTraveler traveler = completeTraveler(1, returnDate);
        traveler.setPassportExpiryDate(returnDate.plusMonths(1));
        when(travelerMapper.selectList(any())).thenReturn(List.of(traveler));

        assertThrows(ServiceException.class, () -> service.confirmTravelerDetails(1L));
    }

    @Test
    void confirmRejectsANonLatinName() {
        LocalDate returnDate = LocalDate.now().plusMonths(3);
        when(orderMapper.selectOne(any())).thenReturn(order(1L, TravelerDetailsStatus.PENDING_CONFIRMATION, returnDate));
        HolidaysOrderTraveler traveler = completeTraveler(1, returnDate);
        traveler.setFirstName("张");
        when(travelerMapper.selectList(any())).thenReturn(List.of(traveler));

        assertThrows(ServiceException.class, () -> service.confirmTravelerDetails(1L));
    }

    @Test
    void confirmRejectsAnOrderThatIsAlreadyConfirmed() {
        when(orderMapper.selectOne(any())).thenReturn(order(1L, TravelerDetailsStatus.CONFIRMED, LocalDate.now().plusMonths(3)));

        assertThrows(ServiceException.class, () -> service.confirmTravelerDetails(1L));
    }

    @Test
    void updateTravelerPassportRejectsEditingAConfirmedOrder() {
        when(orderMapper.selectOne(any())).thenReturn(order(1L, TravelerDetailsStatus.CONFIRMED, LocalDate.now().plusMonths(3)));
        CustomerTravelerPassportBo bo = new CustomerTravelerPassportBo();
        bo.setPassportNumber("PA1234567");
        bo.setPassportExpiryDate(LocalDate.now().plusYears(2));

        assertThrows(ServiceException.class, () -> service.updateTravelerPassport(1L, 10L, bo));
    }
}
