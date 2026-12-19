package com.boxhilltravel.customer;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.domain.HolidaysOrderEvent;
import com.boxhilltravel.core.domain.vo.CustomerSafeOrderEventVo;
import com.boxhilltravel.core.mapper.HolidaysOrderEventMapper;
import com.boxhilltravel.customer.service.impl.CheckoutServiceImpl;
import com.boxhilltravel.customer.service.impl.CustomerOrderServiceImpl;
import com.boxhilltravel.payment.service.StripePaymentService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.system.service.ISysUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** #227 gaps 5-6: the customer order detail/list views must show a real, customer-safe change
 * history and an explicit, correctly-floored amount-due figure. */
@Tag("dev")
class CustomerOrderChangeHistoryTest {

    private HolidaysOrderEventMapper eventMapper;
    private CustomerOrderServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), HolidaysOrderEvent.class);
        eventMapper = mock(HolidaysOrderEventMapper.class);
        service = new CustomerOrderServiceImpl(mock(CheckoutServiceImpl.class), mock(ISysUserService.class),
            null, null, null, eventMapper, null, null, null, null, null,
            mock(StripePaymentService.class), null, null, null, null);
    }

    @Test
    void everyWhitelistedEventTypeMapsToItsOwnFixedCustomerFacingDescription() {
        List<String> whitelistedTypes = List.of("TRAVELER_ADDED", "TRAVELER_REMOVED", "TRAVELER_REPLACED",
            "TRAVELER_EDITED", "DATES_ADJUSTED", "DEPARTURE_CHANGED", "ROOM_ARRANGEMENT_CHANGED",
            "AMENDMENT_PAYMENT_RECEIVED");
        when(eventMapper.selectList(any(Wrapper.class)))
            .thenReturn(whitelistedTypes.stream().map(type -> event(type, "internal note: " + type)).toList());

        List<CustomerSafeOrderEventVo> history = ReflectionTestUtils.invokeMethod(service, "loadCustomerSafeChangeHistory", 1L);

        assertEquals(whitelistedTypes.size(), history.size());
        for (CustomerSafeOrderEventVo vo : history) {
            assertFalse(vo.getDescription().contains("internal note"),
                "the raw internal note must never be shown to the customer, only a fixed description");
            assertTrue(vo.getDescription().endsWith("."), "every customer-facing description must be a real sentence");
        }
    }

    @Test
    void theExposedDescriptionIsAFixedCustomerFacingSentenceNeverTheRawInternalNote() {
        when(eventMapper.selectList(any(Wrapper.class))).thenReturn(List.of(
            event("TRAVELER_REMOVED", "Removed traveller #2 (2 -> 1 travellers); "
                + "remaining travellers are now an odd number - please confirm the room arrangement with the customer")));

        List<CustomerSafeOrderEventVo> history = ReflectionTestUtils.invokeMethod(service, "loadCustomerSafeChangeHistory", 1L);

        assertEquals("A traveller was removed from your booking.", history.get(0).getDescription(),
            "the raw internal note (which can include staff-only asides) must never be shown to the customer verbatim");
    }

    @Test
    void anUnrecognizedEventTypeStillGetsAGenericCustomerFacingDescriptionInsteadOfFailing() {
        when(eventMapper.selectList(any(Wrapper.class)))
            .thenReturn(List.of(event("SOME_FUTURE_EVENT_TYPE", "internal detail")));

        List<CustomerSafeOrderEventVo> history = ReflectionTestUtils.invokeMethod(service, "loadCustomerSafeChangeHistory", 1L);

        assertEquals("Your booking was updated.", history.get(0).getDescription());
    }

    @Test
    void amountDueIsTheFlooredDifferenceBetweenTotalAndPaid() {
        BigDecimal dueAfterAmendment = ReflectionTestUtils.invokeMethod(
            CustomerOrderServiceImpl.class, "computeAmountDue", new BigDecimal("2077.00"), new BigDecimal("2000.00"));
        assertEquals(0, new BigDecimal("77.00").compareTo(dueAfterAmendment));
    }

    @Test
    void amountDueIsNeverNegative() {
        BigDecimal due = ReflectionTestUtils.invokeMethod(
            CustomerOrderServiceImpl.class, "computeAmountDue", new BigDecimal("1000.00"), new BigDecimal("1200.00"));
        assertTrue(due.signum() == 0, "an overpaid/refund-adjusted order must never show a negative amount due");
    }

    @Test
    void amountDueTreatsNullsAsZero() {
        BigDecimal due = ReflectionTestUtils.invokeMethod(CustomerOrderServiceImpl.class, "computeAmountDue", null, null);
        assertEquals(0, BigDecimal.ZERO.compareTo(due));
    }

    private HolidaysOrderEvent event(String type, String note) {
        HolidaysOrderEvent event = new HolidaysOrderEvent();
        event.setEventType(type);
        event.setNote(note);
        event.setCreateTime(LocalDateTime.now());
        return event;
    }
}
