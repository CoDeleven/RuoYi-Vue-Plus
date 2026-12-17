package com.boxhilltravel.core.mapper;

import com.boxhilltravel.core.domain.dto.DashboardCountMonthDto;
import com.boxhilltravel.core.domain.dto.DashboardCurrencyMonthDto;
import com.boxhilltravel.core.domain.dto.DashboardDeparturePassportDto;
import com.boxhilltravel.core.domain.dto.DashboardDepartureRowDto;
import com.boxhilltravel.core.domain.dto.DashboardDepartureStatDto;
import com.boxhilltravel.core.domain.dto.DashboardOrderMonthDto;
import com.boxhilltravel.core.domain.dto.DashboardTopTourCountDto;
import com.boxhilltravel.core.domain.dto.DashboardTourCurrencyAmountDto;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * Read-only aggregate queries for the admin home "Business overview" (see #145).
 */
public interface HolidaysDashboardMapper {

    long countOrdersByStatus(@Param("status") int status);

    long countOrdersByStatusAndDepartureWindow(@Param("statuses") List<Integer> statuses,
                                                @Param("from") LocalDate from,
                                                @Param("to") LocalDate to);

    /**
     * Active orders (status in statuses) with a departure on/after fromDeparture and, when toDeparture
     * is given, on/before it too, having at least one traveller with an incomplete passport.
     */
    long countOrdersWithIncompletePassports(@Param("statuses") List<Integer> statuses,
                                             @Param("fromDeparture") LocalDate fromDeparture,
                                             @Param("toDeparture") LocalDate toDeparture);

    long countUnreadEnquiries();

    long countPendingReviews();

    /** Deposit-paid orders (#136) whose balance is due within the window (inclusive), not yet overdue. */
    long countOrdersWithBalanceDueSoon(@Param("status") int status,
                                        @Param("from") LocalDate from,
                                        @Param("to") LocalDate to);

    /** Deposit-paid orders (#136) whose balance due date has already passed. */
    long countOrdersWithBalanceOverdue(@Param("status") int status, @Param("today") LocalDate today);

    List<DashboardOrderMonthDto> selectMonthlyOrderStats(@Param("statuses") List<Integer> statuses,
                                                          @Param("since") LocalDate since);

    /** Orders that moved to a cancelled/refunded status after having something paid, by update_time. */
    List<DashboardCountMonthDto> selectMonthlyCancellations(@Param("statuses") List<Integer> statuses,
                                                             @Param("since") LocalDate since);

    List<DashboardCurrencyMonthDto> selectMonthlyRevenue(@Param("statuses") List<String> statuses,
                                                          @Param("since") LocalDate since);

    List<DashboardCurrencyMonthDto> selectMonthlyRefunds(@Param("status") String status,
                                                          @Param("since") LocalDate since);

    List<DashboardTopTourCountDto> selectTopTourCounts(@Param("statuses") List<Integer> statuses,
                                                        @Param("since") LocalDate since,
                                                        @Param("limit") int limit);

    List<DashboardTourCurrencyAmountDto> selectTopTourRevenue(@Param("statuses") List<String> statuses,
                                                               @Param("since") LocalDate since,
                                                               @Param("tourIds") Collection<Long> tourIds);

    List<DashboardDepartureRowDto> selectUpcomingDepartures(@Param("statuses") List<Integer> statuses,
                                                             @Param("from") LocalDate from,
                                                             @Param("to") LocalDate to);

    List<DashboardDepartureStatDto> selectDepartureStats(@Param("statuses") List<Integer> statuses,
                                                          @Param("departureIds") Collection<Long> departureIds);

    List<DashboardDeparturePassportDto> selectDeparturePassportIssues(@Param("statuses") List<Integer> statuses,
                                                                       @Param("departureIds") Collection<Long> departureIds);

}
