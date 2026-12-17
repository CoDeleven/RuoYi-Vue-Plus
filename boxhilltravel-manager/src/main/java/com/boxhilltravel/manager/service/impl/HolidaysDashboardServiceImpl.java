package com.boxhilltravel.manager.service.impl;

import com.boxhilltravel.core.domain.dto.DashboardCountMonthDto;
import com.boxhilltravel.core.domain.dto.DashboardCurrencyMonthDto;
import com.boxhilltravel.core.domain.dto.DashboardDeparturePassportDto;
import com.boxhilltravel.core.domain.dto.DashboardDepartureRowDto;
import com.boxhilltravel.core.domain.dto.DashboardDepartureStatDto;
import com.boxhilltravel.core.domain.dto.DashboardOrderMonthDto;
import com.boxhilltravel.core.domain.dto.DashboardTopTourCountDto;
import com.boxhilltravel.core.domain.dto.DashboardTourCurrencyAmountDto;
import com.boxhilltravel.core.mapper.HolidaysDashboardMapper;
import com.boxhilltravel.manager.domain.vo.DashboardCurrencyAmountVo;
import com.boxhilltravel.manager.domain.vo.DashboardMonthStatsVo;
import com.boxhilltravel.manager.domain.vo.DashboardSummaryVo;
import com.boxhilltravel.manager.domain.vo.DashboardTodosVo;
import com.boxhilltravel.manager.domain.vo.DashboardTopTourVo;
import com.boxhilltravel.manager.domain.vo.DashboardUpcomingDepartureVo;
import com.boxhilltravel.core.constant.OrderStatus;
import com.boxhilltravel.manager.service.IHolidaysDashboardService;
import com.boxhilltravel.payment.constant.PaymentStatus;
import com.boxhilltravel.payment.constant.RefundStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Admin home "Business overview" summary service implementation. See issue #145.
 * <p>
 * "Today" and every date window below is computed in the JVM's own timezone (reported as
 * {@code timezone} in the response), matching how every other order/departure date comparison
 * in this codebase already uses {@code LocalDate.now()}.
 */
@RequiredArgsConstructor
@Service
public class HolidaysDashboardServiceImpl implements IHolidaysDashboardService {

    // holidays_order.status: 0 pending, 1 paid, 2 confirmed, 3 completed, 4 cancelled, 5 refunded
    private static final int ORDER_STATUS_PAID = 1;
    private static final List<Integer> ACTIVE_ORDER_STATUSES = List.of(1, 2, 3);
    private static final List<Integer> CANCELLED_ORDER_STATUSES = List.of(4, 5);

    // holidays_departure.status: 1 available, 2 full, 3 ended, 4 cancelled (see plus-ui departureStatusOptions)
    private static final List<Integer> OPEN_DEPARTURE_STATUSES = List.of(1, 2);

    private static final List<String> PAID_PAYMENT_STATUSES =
        List.of(PaymentStatus.PAID, PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.REFUNDED);

    private static final int DEPARTING_SOON_DAYS = 30;
    private static final int PASSPORT_URGENT_DAYS = 60;
    private static final int LOW_NUMBERS_DAYS = 45;
    private static final double NEARLY_FULL_RATIO = 0.85;
    private static final int NEARLY_FULL_SEATS_LEFT = 2;

    private static final int DEFAULT_DEPARTURE_DAYS = 60;
    private static final int MAX_DEPARTURE_DAYS = 180;
    private static final int DEFAULT_TOP_TOURS_LIMIT = 5;
    private static final int MAX_TOP_TOURS_LIMIT = 20;
    private static final int MONTHLY_WINDOW_MONTHS = 12;

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    private final HolidaysDashboardMapper dashboardMapper;

    /** Same setting as the admin "balance due soon" order filter and the first balance-reminder
     * email, so this card matches what staff see there (#136). */
    @Value("${holidays.deposit.first-reminder-days:14}")
    private int balanceDueSoonWindowDays;

    @Override
    public DashboardSummaryVo summary(Integer departureDays, Integer topToursLimit) {
        int resolvedDepartureDays = clamp(departureDays, DEFAULT_DEPARTURE_DAYS, 1, MAX_DEPARTURE_DAYS);
        int resolvedTopToursLimit = clamp(topToursLimit, DEFAULT_TOP_TOURS_LIMIT, 1, MAX_TOP_TOURS_LIMIT);

        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        LocalDate monthlyWindowStart = YearMonth.from(today).minusMonths(MONTHLY_WINDOW_MONTHS - 1L).atDay(1);

        DashboardSummaryVo vo = new DashboardSummaryVo();
        vo.setGeneratedAt(LocalDateTime.now(zone));
        vo.setTimezone(zone.getId());
        vo.setTodos(buildTodos(today));
        vo.setMonthly(buildMonthlySeries(monthlyWindowStart, today));
        vo.setThisMonth(findMonth(vo.getMonthly(), YearMonth.from(today)));
        vo.setLastMonth(findMonth(vo.getMonthly(), YearMonth.from(today).minusMonths(1)));
        vo.setTopTours(buildTopTours(monthlyWindowStart, resolvedTopToursLimit));
        vo.setUpcomingDepartures(buildUpcomingDepartures(today, today.plusDays(resolvedDepartureDays)));
        return vo;
    }

    private DashboardTodosVo buildTodos(LocalDate today) {
        DashboardTodosVo todos = new DashboardTodosVo();
        todos.setPaidAwaitingConfirmation(dashboardMapper.countOrdersByStatus(ORDER_STATUS_PAID));
        todos.setDepartingSoon30(dashboardMapper.countOrdersByStatusAndDepartureWindow(
            List.of(1, 2), today, today.plusDays(DEPARTING_SOON_DAYS)));
        todos.setPassportsIncomplete(dashboardMapper.countOrdersWithIncompletePassports(
            List.of(1, 2), today, null));
        todos.setPassportsIncompleteDeparting60(dashboardMapper.countOrdersWithIncompletePassports(
            List.of(1, 2), today, today.plusDays(PASSPORT_URGENT_DAYS)));
        // #136 (deposits) has shipped: deposit-paid orders with a balance due soon/overdue.
        todos.setBalanceDue(dashboardMapper.countOrdersWithBalanceDueSoon(
            OrderStatus.DEPOSIT_PAID.getCode(), today, today.plusDays(balanceDueSoonWindowDays)));
        todos.setBalanceOverdue(dashboardMapper.countOrdersWithBalanceOverdue(
            OrderStatus.DEPOSIT_PAID.getCode(), today));
        todos.setUnreadEnquiries(dashboardMapper.countUnreadEnquiries());
        todos.setPendingReviews(dashboardMapper.countPendingReviews());
        return todos;
    }

    private List<DashboardMonthStatsVo> buildMonthlySeries(LocalDate since, LocalDate today) {
        Map<String, DashboardMonthStatsVo> byMonth = new LinkedHashMap<>();
        YearMonth cursor = YearMonth.from(since);
        YearMonth end = YearMonth.from(today);
        while (!cursor.isAfter(end)) {
            DashboardMonthStatsVo month = new DashboardMonthStatsVo();
            month.setMonth(cursor.format(MONTH_FORMAT));
            byMonth.put(month.getMonth(), month);
            cursor = cursor.plusMonths(1);
        }

        for (DashboardOrderMonthDto row : dashboardMapper.selectMonthlyOrderStats(ACTIVE_ORDER_STATUSES, since)) {
            DashboardMonthStatsVo month = byMonth.get(row.getMonth());
            if (month == null) continue;
            month.setOrders(row.getOrders() == null ? 0 : row.getOrders());
            month.setTravellers(row.getTravellers() == null ? 0 : row.getTravellers());
        }
        for (DashboardCountMonthDto row : dashboardMapper.selectMonthlyCancellations(CANCELLED_ORDER_STATUSES, since)) {
            DashboardMonthStatsVo month = byMonth.get(row.getMonth());
            if (month == null) continue;
            month.setCancellations(row.getCount() == null ? 0 : row.getCount());
        }
        for (DashboardCurrencyMonthDto row : dashboardMapper.selectMonthlyRevenue(PAID_PAYMENT_STATUSES, since)) {
            DashboardMonthStatsVo month = byMonth.get(row.getMonth());
            if (month == null) continue;
            month.getRevenue().add(new DashboardCurrencyAmountVo(row.getCurrency(), scaled(row.getAmount())));
        }
        for (DashboardCurrencyMonthDto row : dashboardMapper.selectMonthlyRefunds(RefundStatus.SUCCEEDED, since)) {
            DashboardMonthStatsVo month = byMonth.get(row.getMonth());
            if (month == null) continue;
            month.getRefunds().add(new DashboardCurrencyAmountVo(row.getCurrency(), scaled(row.getAmount())));
        }
        return new ArrayList<>(byMonth.values());
    }

    private DashboardMonthStatsVo findMonth(List<DashboardMonthStatsVo> monthly, YearMonth yearMonth) {
        String key = yearMonth.format(MONTH_FORMAT);
        return monthly.stream().filter(m -> key.equals(m.getMonth())).findFirst().orElseGet(() -> {
            DashboardMonthStatsVo empty = new DashboardMonthStatsVo();
            empty.setMonth(key);
            return empty;
        });
    }

    private List<DashboardTopTourVo> buildTopTours(LocalDate since, int limit) {
        List<DashboardTopTourCountDto> counts = dashboardMapper.selectTopTourCounts(ACTIVE_ORDER_STATUSES, since, limit);
        if (counts.isEmpty()) {
            return List.of();
        }
        Set<Long> tourIds = counts.stream().map(DashboardTopTourCountDto::getTourId).collect(java.util.stream.Collectors.toSet());
        Map<Long, List<DashboardCurrencyAmountVo>> revenueByTour = new LinkedHashMap<>();
        for (DashboardTourCurrencyAmountDto row : dashboardMapper.selectTopTourRevenue(PAID_PAYMENT_STATUSES, since, tourIds)) {
            revenueByTour.computeIfAbsent(row.getTourId(), id -> new ArrayList<>())
                .add(new DashboardCurrencyAmountVo(row.getCurrency(), scaled(row.getAmount())));
        }

        List<DashboardTopTourVo> result = new ArrayList<>();
        for (DashboardTopTourCountDto count : counts) {
            DashboardTopTourVo tour = new DashboardTopTourVo();
            tour.setTourId(count.getTourId());
            tour.setTourName(count.getTourName());
            tour.setOrders(count.getOrders() == null ? 0 : count.getOrders());
            tour.setTravellers(count.getTravellers() == null ? 0 : count.getTravellers());
            tour.setRevenue(revenueByTour.getOrDefault(count.getTourId(), new ArrayList<>()));
            result.add(tour);
        }
        return result;
    }

    private List<DashboardUpcomingDepartureVo> buildUpcomingDepartures(LocalDate from, LocalDate to) {
        List<DashboardDepartureRowDto> rows = dashboardMapper.selectUpcomingDepartures(OPEN_DEPARTURE_STATUSES, from, to);
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<Long> departureIds = rows.stream().map(DashboardDepartureRowDto::getDepartureId).collect(java.util.stream.Collectors.toSet());

        Map<Long, DashboardDepartureStatDto> statsByDeparture = new LinkedHashMap<>();
        for (DashboardDepartureStatDto row : dashboardMapper.selectDepartureStats(ACTIVE_ORDER_STATUSES, departureIds)) {
            statsByDeparture.put(row.getDepartureId(), row);
        }
        Map<Long, Long> passportIssuesByDeparture = new LinkedHashMap<>();
        for (DashboardDeparturePassportDto row : dashboardMapper.selectDeparturePassportIssues(ACTIVE_ORDER_STATUSES, departureIds)) {
            passportIssuesByDeparture.put(row.getDepartureId(), row.getIncompleteCount() == null ? 0L : row.getIncompleteCount());
        }

        LocalDate lowNumbersCutoff = from.plusDays(LOW_NUMBERS_DAYS);
        List<DashboardUpcomingDepartureVo> result = new ArrayList<>();
        for (DashboardDepartureRowDto row : rows) {
            DashboardDepartureStatDto stats = statsByDeparture.get(row.getDepartureId());
            long orders = stats == null || stats.getOrders() == null ? 0 : stats.getOrders();
            long paidTravellers = stats == null || stats.getPaidTravellers() == null ? 0 : stats.getPaidTravellers();

            DashboardUpcomingDepartureVo departure = new DashboardUpcomingDepartureVo();
            departure.setDepartureId(row.getDepartureId());
            departure.setTourId(row.getTourId());
            departure.setTourName(row.getTourName());
            departure.setDepartureDate(row.getDepartureDate());
            departure.setReturnDate(row.getReturnDate());
            departure.setMaxCapacity(row.getMaxCapacity());
            departure.setMinCapacity(row.getMinCapacity());
            departure.setBookedCount(row.getBookedCount());
            departure.setAvailableCount(row.getAvailableCount());
            departure.setOrders(orders);
            departure.setPaidTravellers(paidTravellers);
            departure.setPassportsIncomplete(passportIssuesByDeparture.getOrDefault(row.getDepartureId(), 0L));

            boolean availableLow = row.getAvailableCount() != null && row.getAvailableCount() <= NEARLY_FULL_SEATS_LEFT;
            boolean bookedRatioHigh = row.getMaxCapacity() != null && row.getMaxCapacity() > 0 && row.getBookedCount() != null
                && (double) row.getBookedCount() / row.getMaxCapacity() >= NEARLY_FULL_RATIO;
            departure.setNearlyFull(availableLow || bookedRatioHigh);
            departure.setFull(row.getAvailableCount() != null && row.getAvailableCount() <= 0);
            departure.setLowNumbers(row.getMinCapacity() != null && paidTravellers < row.getMinCapacity()
                && !row.getDepartureDate().isAfter(lowNumbersCutoff));
            result.add(departure);
        }
        return result;
    }

    private int clamp(Integer value, int defaultValue, int min, int max) {
        int resolved = value == null ? defaultValue : value;
        return Math.max(min, Math.min(max, resolved));
    }

    private java.math.BigDecimal scaled(java.math.BigDecimal amount) {
        return (amount == null ? java.math.BigDecimal.ZERO : amount).setScale(2, java.math.RoundingMode.HALF_UP);
    }

}
