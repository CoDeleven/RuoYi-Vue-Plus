package com.boxhilltravel.manager;

import com.boxhilltravel.core.constant.OrderStatus;
import com.boxhilltravel.core.domain.dto.DashboardDepartureRowDto;
import com.boxhilltravel.core.domain.dto.DashboardDepartureStatDto;
import com.boxhilltravel.core.domain.dto.DashboardOrderMonthDto;
import com.boxhilltravel.core.mapper.HolidaysDashboardMapper;
import com.boxhilltravel.manager.domain.vo.DashboardSummaryVo;
import com.boxhilltravel.manager.domain.vo.DashboardUpcomingDepartureVo;
import com.boxhilltravel.manager.service.impl.HolidaysDashboardServiceImpl;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HolidaysDashboardServiceImplTest {

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    @Mock
    private HolidaysDashboardMapper dashboardMapper;

    private HolidaysDashboardServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new HolidaysDashboardServiceImpl(dashboardMapper);
        ReflectionTestUtils.setField(service, "balanceDueSoonWindowDays", 14);
        lenient().when(dashboardMapper.countOrdersByStatus(anyInt())).thenReturn(0L);
        lenient().when(dashboardMapper.countOrdersByStatusAndDepartureWindow(any(), any(), any())).thenReturn(0L);
        lenient().when(dashboardMapper.countOrdersWithIncompletePassports(any(), any(), any())).thenReturn(0L);
        lenient().when(dashboardMapper.countUnreadEnquiries()).thenReturn(0L);
        lenient().when(dashboardMapper.countPendingReviews()).thenReturn(0L);
        lenient().when(dashboardMapper.countOrdersWithBalanceDueSoon(anyInt(), any(), any())).thenReturn(0L);
        lenient().when(dashboardMapper.countOrdersWithBalanceOverdue(anyInt(), any())).thenReturn(0L);
        lenient().when(dashboardMapper.selectMonthlyOrderStats(any(), any())).thenReturn(List.of());
        lenient().when(dashboardMapper.selectMonthlyCancellations(any(), any())).thenReturn(List.of());
        lenient().when(dashboardMapper.selectMonthlyRevenue(any(), any())).thenReturn(List.of());
        lenient().when(dashboardMapper.selectMonthlyRefunds(any(), any())).thenReturn(List.of());
        lenient().when(dashboardMapper.selectTopTourCounts(any(), any(), anyInt())).thenReturn(List.of());
        lenient().when(dashboardMapper.selectUpcomingDepartures(any(), any(), any())).thenReturn(List.of());
    }

    @Test
    void monthlySeriesCoversTwelveMonthsOldestFirstAndFillsGaps() {
        YearMonth currentMonth = YearMonth.from(LocalDate.now());
        String currentKey = currentMonth.format(MONTH_FORMAT);
        String lastMonthKey = currentMonth.minusMonths(1).format(MONTH_FORMAT);
        String oldestKey = currentMonth.minusMonths(11).format(MONTH_FORMAT);
        String twoMonthsAgoKey = currentMonth.minusMonths(2).format(MONTH_FORMAT);

        DashboardOrderMonthDto row = new DashboardOrderMonthDto();
        row.setMonth(twoMonthsAgoKey);
        row.setOrders(5L);
        row.setTravellers(11L);
        when(dashboardMapper.selectMonthlyOrderStats(any(), any())).thenReturn(List.of(row));

        DashboardSummaryVo result = service.summary(null, null);

        Assertions.assertEquals(12, result.getMonthly().size());
        Assertions.assertEquals(oldestKey, result.getMonthly().get(0).getMonth());
        Assertions.assertEquals(currentKey, result.getMonthly().get(11).getMonth());

        var filled = result.getMonthly().stream().filter(m -> m.getMonth().equals(twoMonthsAgoKey)).findFirst().orElseThrow();
        Assertions.assertEquals(5, filled.getOrders());
        Assertions.assertEquals(11, filled.getTravellers());

        var empty = result.getMonthly().stream().filter(m -> m.getMonth().equals(currentKey)).findFirst().orElseThrow();
        Assertions.assertEquals(0, empty.getOrders());

        Assertions.assertEquals(currentKey, result.getThisMonth().getMonth());
        Assertions.assertEquals(lastMonthKey, result.getLastMonth().getMonth());
    }

    @Test
    void clampsDepartureDaysAndTopToursLimitToTheirConfiguredBounds() {
        LocalDate today = LocalDate.now();

        service.summary(1000, 1000);
        verify(dashboardMapper).selectUpcomingDepartures(any(), eq(today), eq(today.plusDays(180)));
        verify(dashboardMapper).selectTopTourCounts(any(), any(), eq(20));

        service.summary(0, 0);
        verify(dashboardMapper).selectUpcomingDepartures(any(), eq(today), eq(today.plusDays(1)));
        verify(dashboardMapper).selectTopTourCounts(any(), any(), eq(1));
    }

    @Test
    void balanceDueTodosQueryDepositPaidOrdersWithinTheConfiguredWindow() {
        LocalDate today = LocalDate.now();
        when(dashboardMapper.countOrdersWithBalanceDueSoon(eq(OrderStatus.DEPOSIT_PAID.getCode()), eq(today), eq(today.plusDays(14))))
            .thenReturn(3L);
        when(dashboardMapper.countOrdersWithBalanceOverdue(eq(OrderStatus.DEPOSIT_PAID.getCode()), eq(today)))
            .thenReturn(2L);

        DashboardSummaryVo result = service.summary(null, null);

        Assertions.assertEquals(3L, result.getTodos().getBalanceDue());
        Assertions.assertEquals(2L, result.getTodos().getBalanceOverdue());
    }

    @Test
    void balanceDueTodosUseTheConfiguredFirstReminderWindowNotAHardcodedOne() {
        ReflectionTestUtils.setField(service, "balanceDueSoonWindowDays", 21);
        LocalDate today = LocalDate.now();

        service.summary(null, null);

        verify(dashboardMapper).countOrdersWithBalanceDueSoon(
            OrderStatus.DEPOSIT_PAID.getCode(), today, today.plusDays(21));
    }

    @Test
    void departureFlagsReflectCapacityAndPassportRules() {
        LocalDate today = LocalDate.now();

        DashboardDepartureRowDto nearlyFullBySeats = departureRow(1L, today.plusDays(10), 16L, 6L, 15L, 1L);
        DashboardDepartureRowDto nearlyFullByRatio = departureRow(2L, today.plusDays(10), 20L, 6L, 18L, 3L);
        DashboardDepartureRowDto full = departureRow(3L, today.plusDays(10), 10L, 4L, 10L, 0L);
        DashboardDepartureRowDto lowNumbersSoon = departureRow(4L, today.plusDays(30), 16L, 8L, 2L, 14L);
        DashboardDepartureRowDto lowNumbersButFar = departureRow(5L, today.plusDays(90), 16L, 8L, 2L, 14L);
        when(dashboardMapper.selectUpcomingDepartures(any(), any(), any()))
            .thenReturn(List.of(nearlyFullBySeats, nearlyFullByRatio, full, lowNumbersSoon, lowNumbersButFar));

        DashboardDepartureStatDto fewPaidTravellers = new DashboardDepartureStatDto();
        fewPaidTravellers.setDepartureId(4L);
        fewPaidTravellers.setOrders(1L);
        fewPaidTravellers.setPaidTravellers(1L);
        DashboardDepartureStatDto fewPaidTravellersFar = new DashboardDepartureStatDto();
        fewPaidTravellersFar.setDepartureId(5L);
        fewPaidTravellersFar.setOrders(1L);
        fewPaidTravellersFar.setPaidTravellers(1L);
        when(dashboardMapper.selectDepartureStats(any(), any())).thenReturn(List.of(fewPaidTravellersFar, fewPaidTravellers));
        when(dashboardMapper.selectDeparturePassportIssues(any(), any())).thenReturn(List.of());

        DashboardSummaryVo result = service.summary(120, 5);
        var byId = result.getUpcomingDepartures().stream()
            .collect(java.util.stream.Collectors.toMap(DashboardUpcomingDepartureVo::getDepartureId, d -> d));

        Assertions.assertTrue(byId.get(1L).isNearlyFull(), "2 seats left should be nearly full");
        Assertions.assertTrue(byId.get(2L).isNearlyFull(), "90% booked should be nearly full");
        Assertions.assertTrue(byId.get(3L).isFull());
        Assertions.assertFalse(byId.get(1L).isFull());
        Assertions.assertTrue(byId.get(4L).isLowNumbers(), "under min capacity and departing within 45 days");
        Assertions.assertFalse(byId.get(5L).isLowNumbers(), "under min capacity but departing in 90 days, not urgent");
    }

    private DashboardDepartureRowDto departureRow(Long id, LocalDate departureDate, Long maxCapacity, Long minCapacity,
                                                    Long bookedCount, Long availableCount) {
        DashboardDepartureRowDto row = new DashboardDepartureRowDto();
        row.setDepartureId(id);
        row.setTourId(100L);
        row.setTourName("Test tour");
        row.setDepartureDate(departureDate);
        row.setReturnDate(departureDate.plusDays(7));
        row.setMaxCapacity(maxCapacity);
        row.setMinCapacity(minCapacity);
        row.setBookedCount(bookedCount);
        row.setAvailableCount(availableCount);
        return row;
    }

}
