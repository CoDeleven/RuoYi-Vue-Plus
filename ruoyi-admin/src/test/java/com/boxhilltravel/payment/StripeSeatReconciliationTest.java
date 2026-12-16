package com.boxhilltravel.payment;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.payment.config.StripeProperties;
import com.boxhilltravel.payment.service.StripeCurrencyResolver;
import com.boxhilltravel.payment.service.StripePaymentService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** #152 B1/B2c: seat release must not reopen a departure staff closed by hand, and a late Stripe
 * success should win its seats back before being refunded. */
@Tag("dev")
@Tag("prod")
class StripeSeatReconciliationTest {

    private HolidaysDepartureMapper departures;
    private StripePaymentService service;
    private final List<LambdaUpdateWrapper<HolidaysDeparture>> departureUpdates = new ArrayList<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysDeparture.class);
        departures = mock(HolidaysDepartureMapper.class);
        when(departures.update(isNull(), any(Wrapper.class))).thenAnswer(invocation -> {
            departureUpdates.add(invocation.getArgument(1));
            return 1;
        });
        service = new StripePaymentService(new StripeProperties(), null, mock(StripeCurrencyResolver.class),
            mock(HolidaysOrderMapper.class), mock(HolidaysOrderPaymentMapper.class), departures,
            Clock.systemDefaultZone());
    }

    private HolidaysOrder orderFor(long departureId, int travelerCount) {
        HolidaysOrder order = new HolidaysOrder();
        order.setId(1L);
        order.setDepartureId(departureId);
        order.setTravelerCount(travelerCount);
        return order;
    }

    @Test
    void releaseSeatsOnlyReopensADepartureThatBecameFullAutomatically() {
        ReflectionTestUtils.invokeMethod(service, "releaseSeats", orderFor(55L, 2));
        assertEquals(1, departureUpdates.size());
        String sqlSet = departureUpdates.get(0).getSqlSet();
        assertTrue(sqlSet.contains("CASE WHEN status = 2 AND"), "must condition the reopen on how the departure became full");
        assertTrue(sqlSet.contains("available_count"), "must check available_count, not just the status column");
    }

    @Test
    void reserveSeatsIfAvailableSucceedsWhenSeatsAreOpen() {
        boolean reserved = service.reserveSeatsIfAvailable(orderFor(55L, 2));

        assertTrue(reserved);
        // The reservation update, plus the conditional auto-close update (a no-op in the real
        // database unless it actually emptied the departure, enforced by its own WHERE clause).
        assertEquals(2, departureUpdates.size());
        LambdaUpdateWrapper<HolidaysDeparture> reservationUpdate = departureUpdates.get(0);
        assertTrue(reservationUpdate.getSqlSet().contains("available_count - "));
        LambdaUpdateWrapper<HolidaysDeparture> autoCloseUpdate = departureUpdates.get(1);
        assertTrue(autoCloseUpdate.getSqlSet().contains("status=") || autoCloseUpdate.getSqlSet().contains("status ="),
            "must set the status column");
        assertTrue(autoCloseUpdate.getParamNameValuePairs().containsValue(Integer.valueOf(2)),
            "must flip the departure to Full once it is actually emptied");
    }

    @Test
    void reserveSeatsIfAvailableFailsWhenTheUpdateMatchesNoRows() {
        when(departures.update(isNull(), any(Wrapper.class))).thenReturn(0);

        boolean reserved = service.reserveSeatsIfAvailable(orderFor(55L, 2));

        assertFalse(reserved, "no seats won back means the caller must refund instead of accepting the order");
    }

    @Test
    void reserveSeatsIfAvailableSkipsOrdersWithNoDeparture() {
        HolidaysOrder noDeparture = new HolidaysOrder();
        noDeparture.setId(2L);
        noDeparture.setTravelerCount(2);

        boolean reserved = service.reserveSeatsIfAvailable(noDeparture);

        assertTrue(reserved, "an order with no departure has no seats to reconcile");
        assertEquals(0, departureUpdates.size());
    }
}
