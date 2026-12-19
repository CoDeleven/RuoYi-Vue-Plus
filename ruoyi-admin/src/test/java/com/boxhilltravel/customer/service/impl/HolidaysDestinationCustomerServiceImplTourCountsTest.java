package com.boxhilltravel.customer.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.boxhilltravel.core.domain.HolidaysDestination;
import com.boxhilltravel.core.domain.HolidaysTourItinerary;
import com.boxhilltravel.core.mapper.HolidaysDestinationMapper;
import com.boxhilltravel.core.mapper.HolidaysDestinationPageContentMapper;
import com.boxhilltravel.core.mapper.HolidaysDestinationTagRelMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.dromara.system.api.OssService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * #194: the tour_counts endpoint (41 countries, 4-5s on prod) used to run one fresh destination
 * query per tree node per country. These tests exercise the fixed, package-private
 * {@code doQueryTourCounts} directly, bypassing {@code PublicApiCache} (which needs a live Spring
 * context for RedisUtils, not available in a plain Mockito unit test).
 */
@Tag("dev")
class HolidaysDestinationCustomerServiceImplTourCountsTest {

    private HolidaysDestinationMapper destinationMapper;
    private HolidaysTourItineraryMapper itineraryMapper;
    private HolidaysDestinationCustomerServiceImpl service;

    private static final Long CONTINENT_ID = 1L;
    private static final Long COUNTRY_A_ID = 10L;
    private static final Long COUNTRY_B_ID = 20L;
    private static final Long CITY_A1_ID = 11L;
    private static final Long CITY_B1_ID = 21L;
    private static final Long SUB_AREA_ID = 12L;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), HolidaysDestination.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), HolidaysTourItinerary.class);
        destinationMapper = mock(HolidaysDestinationMapper.class);
        itineraryMapper = mock(HolidaysTourItineraryMapper.class);
        HolidaysDestinationPageContentMapper pageContentMapper = mock(HolidaysDestinationPageContentMapper.class);
        HolidaysDestinationTagRelMapper destinationTagRelMapper = mock(HolidaysDestinationTagRelMapper.class);
        HolidaysTourMapper tourMapper = mock(HolidaysTourMapper.class);
        OssService ossService = mock(OssService.class);
        service = new HolidaysDestinationCustomerServiceImpl(
            destinationMapper, pageContentMapper, itineraryMapper, destinationTagRelMapper, tourMapper, ossService);
    }

    private HolidaysDestination destination(Long id, Long parentId, Long level) {
        HolidaysDestination destination = new HolidaysDestination();
        destination.setId(id);
        destination.setParentId(parentId);
        destination.setLevel(level);
        destination.setStatus(1L);
        destination.setDeletedAt(null);
        destination.setSort(0);
        return destination;
    }

    private HolidaysTourItinerary itinerary(Long tourId, Integer fromDestinationId, Integer toDestinationId) {
        HolidaysTourItinerary itinerary = new HolidaysTourItinerary();
        itinerary.setTourId(tourId);
        itinerary.setFromDestinationId(fromDestinationId);
        itinerary.setToDestinationId(toDestinationId);
        return itinerary;
    }

    @Test
    void runsOneBulkDestinationQuery_insteadOfOnePerCountryPerTreeNode() {
        // Continent -> Country A -> City A1 (with a sub-area) ; Continent -> Country B -> City B1
        HolidaysDestination continent = destination(CONTINENT_ID, 0L, 1L);
        HolidaysDestination countryA = destination(COUNTRY_A_ID, CONTINENT_ID, 2L);
        HolidaysDestination countryB = destination(COUNTRY_B_ID, CONTINENT_ID, 2L);
        HolidaysDestination cityA1 = destination(CITY_A1_ID, COUNTRY_A_ID, 3L);
        HolidaysDestination subArea = destination(SUB_AREA_ID, CITY_A1_ID, 4L);
        HolidaysDestination cityB1 = destination(CITY_B1_ID, COUNTRY_B_ID, 3L);
        List<HolidaysDestination> allActiveDestinations = List.of(continent, countryA, countryB, cityA1, subArea, cityB1);
        List<HolidaysDestination> countries = List.of(countryA, countryB);

        // First selectList call = the country-level lookup; the second (and only other) call = the
        // one bulk fetch of every active destination used to build the in-memory parent/child map.
        // Before the fix, a fresh query ran per destination node per country instead of these two.
        when(destinationMapper.selectList(any())).thenReturn(countries, allActiveDestinations);

        HolidaysTourItinerary tourOne = itinerary(100L, SUB_AREA_ID.intValue(), CITY_B1_ID.intValue());
        when(itineraryMapper.selectList(any())).thenReturn(List.of(tourOne));

        Set<Long> resolvedCountryIds = new LinkedHashSet<>(List.of(COUNTRY_A_ID, COUNTRY_B_ID));
        Map<Long, Long> result = service.doQueryTourCounts(resolvedCountryIds);

        verify(destinationMapper, times(2)).selectList(any());
        assertEquals(1L, result.get(COUNTRY_A_ID));
        assertEquals(1L, result.get(COUNTRY_B_ID));
    }

    @Test
    void countryWithNoMatchingTourStaysAtZero_ratherThanBeingOmitted() {
        HolidaysDestination continent = destination(CONTINENT_ID, 0L, 1L);
        HolidaysDestination countryA = destination(COUNTRY_A_ID, CONTINENT_ID, 2L);
        HolidaysDestination cityA1 = destination(CITY_A1_ID, COUNTRY_A_ID, 3L);
        List<HolidaysDestination> allActiveDestinations = List.of(continent, countryA, cityA1);
        // Only country A actually matches the level=2/status=1 lookup; country B's id was requested
        // but doesn't resolve to an active country (e.g. disabled or wrong level).
        when(destinationMapper.selectList(any())).thenReturn(List.of(countryA), allActiveDestinations);
        when(itineraryMapper.selectList(any())).thenReturn(List.of());

        Set<Long> resolvedCountryIds = new LinkedHashSet<>(List.of(COUNTRY_A_ID, COUNTRY_B_ID));
        Map<Long, Long> result = service.doQueryTourCounts(resolvedCountryIds);

        assertEquals(0L, result.get(COUNTRY_A_ID));
        assertEquals(0L, result.get(COUNTRY_B_ID));
    }

}
