package com.boxhilltravel.customer;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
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
import org.dromara.common.satoken.utils.LoginHelper;
import org.dromara.system.service.ISysUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** #55: customers can add or fix a traveller's passport details after booking. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class CustomerTravelerPassportUpdateTest {

    @Mock
    private HolidaysOrderMapper orderMapper;
    @Mock
    private HolidaysOrderTravelerMapper travelerMapper;
    @Mock
    private OrderEventRecorder eventRecorder;

    private CustomerOrderServiceImpl service;
    private MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysOrder.class);
        service = new CustomerOrderServiceImpl(mock(CheckoutServiceImpl.class), mock(ISysUserService.class),
            orderMapper, travelerMapper, eventRecorder, null, null, null, null, null, null, mock(StripePaymentService.class), null, null, null, null);
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(55L);
    }

    private HolidaysOrder order(long id, int status, LocalDate returnDate) {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(id);
        order.setStatus(status);
        order.setReturnDate(returnDate);
        return order;
    }

    private CustomerTravelerPassportBo validBo() {
        CustomerTravelerPassportBo bo = new CustomerTravelerPassportBo();
        bo.setPassportNumber("PA1234567");
        bo.setPassportExpiryDate(LocalDate.now().plusYears(2));
        return bo;
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        loginHelper.close();
    }

    @Test
    void savesThePassportOnTheCallersOwnOrder() {
        when(orderMapper.selectOne(any())).thenReturn(order(1L, 1, LocalDate.now().plusMonths(6)));
        HolidaysOrderTraveler traveler = new HolidaysOrderTraveler();
        traveler.setId(10L);
        traveler.setOrderId(1L);
        traveler.setTravelerNo(1);
        when(travelerMapper.selectById(10L)).thenReturn(traveler);

        assertEquals(true, service.updateTravelerPassport(1L, 10L, validBo()));

        assertEquals("PA1234567", traveler.getPassportNumber());
        verify(travelerMapper).updateById(traveler);
        verify(eventRecorder).record(eq(1L), isNull(), isNull(), eq("TRAVELER_EDITED"), any(), isNull());
    }

    @Test
    void rejectsATravelerFromAnotherOrder() {
        when(orderMapper.selectOne(any())).thenReturn(order(1L, 1, LocalDate.now().plusMonths(6)));
        HolidaysOrderTraveler traveler = new HolidaysOrderTraveler();
        traveler.setId(10L);
        traveler.setOrderId(999L);
        when(travelerMapper.selectById(10L)).thenReturn(traveler);

        assertThrows(ServiceException.class, () -> service.updateTravelerPassport(1L, 10L, validBo()));
    }

    @Test
    void rejectsAnOrderThatDoesNotBelongToTheCaller() {
        // queryById's own WHERE clause (id + customerUserId) already excludes another
        // customer's order; selectVoOne simply returns null in that case.
        when(orderMapper.selectOne(any())).thenReturn(null);

        assertThrows(ServiceException.class, () -> service.updateTravelerPassport(1L, 10L, validBo()));
    }

    @Test
    void rejectsAPassportThatExpiresBeforeTheReturnDate() {
        when(orderMapper.selectOne(any())).thenReturn(order(1L, 1, LocalDate.now().plusMonths(6)));
        CustomerTravelerPassportBo bo = validBo();
        bo.setPassportExpiryDate(LocalDate.now().plusMonths(1));

        assertThrows(ServiceException.class, () -> service.updateTravelerPassport(1L, 10L, bo));
    }

    @Test
    void rejectsEditingACancelledOrder() {
        when(orderMapper.selectOne(any())).thenReturn(order(1L, 4, LocalDate.now().plusMonths(6)));

        assertThrows(ServiceException.class, () -> service.updateTravelerPassport(1L, 10L, validBo()));
    }

    @Test
    void allowsEditingAStillPendingOrder() {
        when(orderMapper.selectOne(any())).thenReturn(order(1L, 0, LocalDate.now().plusMonths(6)));
        HolidaysOrderTraveler traveler = new HolidaysOrderTraveler();
        traveler.setId(10L);
        traveler.setOrderId(1L);
        when(travelerMapper.selectById(10L)).thenReturn(traveler);

        assertEquals(true, service.updateTravelerPassport(1L, 10L, validBo()));
    }
}
