package com.boxhilltravel.manager;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.vo.HolidaysDepartureVo;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.manager.service.impl.HolidaysDepartureServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.common.core.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** #152 B4: departure deletion must be blocked when orders still reference it, and saved
 * departures must have sane dates/capacity/pricing. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HolidaysDepartureServiceImplTest {

    @Mock
    private HolidaysDepartureMapper departureMapper;
    @Mock
    private HolidaysOrderMapper orderMapper;

    private HolidaysDepartureServiceImpl service;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, "test"), HolidaysOrder.class);
        service = new HolidaysDepartureServiceImpl(departureMapper, orderMapper);
        lenient().when(orderMapper.selectList(any())).thenReturn(List.of());
    }

    @Test
    void deleteIsBlockedWhenAnActiveOrderStillReferencesTheDeparture() {
        HolidaysOrder active = new HolidaysOrder();
        active.setDepartureId(55L);
        when(orderMapper.selectList(any())).thenReturn(List.of(active));

        assertThrows(ServiceException.class, () -> service.deleteWithValidByIds(List.of(55L), true));
    }

    @Test
    void deleteSucceedsWhenNoOrdersReferenceTheDeparture() {
        when(departureMapper.deleteByIds(List.of(55L))).thenReturn(1);

        assertEquals(true, service.deleteWithValidByIds(List.of(55L), true));
    }

    @Test
    void deleteSkipsTheOrderCheckWhenValidationIsNotRequested() {
        when(departureMapper.deleteByIds(List.of(55L))).thenReturn(1);

        assertEquals(true, service.deleteWithValidByIds(List.of(55L), false));
    }

    @Test
    void returnDateBeforeDepartureDateIsRejected() {
        HolidaysDeparture entity = validEntity();
        entity.setDepartureDate(LocalDate.of(2026, 3, 10));
        entity.setReturnDate(LocalDate.of(2026, 3, 5));

        assertThrows(ServiceException.class, () -> invokeValidate(entity));
    }

    @Test
    void capacityBelowOneIsRejected() {
        HolidaysDeparture entity = validEntity();
        entity.setMaxCapacity(0L);

        assertThrows(ServiceException.class, () -> invokeValidate(entity));
    }

    @Test
    void minCapacityAboveMaxCapacityIsRejected() {
        HolidaysDeparture entity = validEntity();
        entity.setMaxCapacity(10L);
        entity.setMinCapacity(11L);

        assertThrows(ServiceException.class, () -> invokeValidate(entity));
    }

    @Test
    void negativePriceIsRejected() {
        HolidaysDeparture entity = validEntity();
        entity.setBasePrice(new BigDecimal("-1"));

        assertThrows(ServiceException.class, () -> invokeValidate(entity));
    }

    @Test
    void aSaneDepartureIsAccepted() {
        assertDoesNotThrow(() -> invokeValidate(validEntity()));
    }

    @Test
    void durationDaysIsComputedFromTheDatesRegardlessOfWhatWasSent() {
        HolidaysDeparture entity = validEntity();
        entity.setDepartureDate(LocalDate.of(2026, 3, 1));
        entity.setReturnDate(LocalDate.of(2026, 3, 5));
        entity.setDurationDays(999L);

        ReflectionTestUtils.invokeMethod(service, "computeDurationDays", entity);

        assertEquals(5L, entity.getDurationDays(), "Mon-Fri is an inclusive 5-day trip, not whatever the client sent");
    }

    @Test
    void seatBreakdownSplitsPaidFromHeldUnpaidTravelers() {
        HolidaysOrder paid = new HolidaysOrder();
        paid.setDepartureId(55L);
        paid.setStatus(1);
        paid.setTravelerCount(2);
        HolidaysOrder depositPaid = new HolidaysOrder();
        depositPaid.setDepartureId(55L);
        depositPaid.setStatus(6);
        depositPaid.setTravelerCount(1);
        HolidaysOrder pending = new HolidaysOrder();
        pending.setDepartureId(55L);
        pending.setStatus(0);
        pending.setTravelerCount(3);
        HolidaysOrder cancelled = new HolidaysOrder();
        cancelled.setDepartureId(55L);
        cancelled.setStatus(4);
        cancelled.setTravelerCount(99);
        when(orderMapper.selectList(any())).thenReturn(List.of(paid, depositPaid, pending));

        HolidaysDepartureVo vo = new HolidaysDepartureVo();
        vo.setId(55L);
        ReflectionTestUtils.invokeMethod(service, "enrichSeatBreakdown", List.of(vo));

        assertEquals(3L, vo.getPaidTravelerCount(), "PAID (2) and DEPOSIT_PAID (1) both count as paid");
        assertEquals(3L, vo.getHeldUnpaidTravelerCount());
    }

    @Test
    void seatBreakdownIsZeroWhenNoOrdersHoldThisDeparturesSeats() {
        when(orderMapper.selectList(any())).thenReturn(List.of());

        HolidaysDepartureVo vo = new HolidaysDepartureVo();
        vo.setId(55L);
        ReflectionTestUtils.invokeMethod(service, "enrichSeatBreakdown", List.of(vo));

        assertEquals(0L, vo.getPaidTravelerCount());
        assertEquals(0L, vo.getHeldUnpaidTravelerCount());
    }

    private void invokeValidate(HolidaysDeparture entity) {
        ReflectionTestUtils.invokeMethod(service, "validEntityBeforeSave", entity);
    }

    private HolidaysDeparture validEntity() {
        HolidaysDeparture entity = new HolidaysDeparture();
        entity.setTourId(1L);
        entity.setDepartureDate(LocalDate.of(2026, 3, 1));
        entity.setReturnDate(LocalDate.of(2026, 3, 8));
        entity.setDurationDays(8L);
        entity.setMaxCapacity(10L);
        entity.setMinCapacity(2L);
        entity.setBasePrice(new BigDecimal("1000"));
        entity.setSalePrice(new BigDecimal("900"));
        entity.setStatus(1);
        return entity;
    }
}
