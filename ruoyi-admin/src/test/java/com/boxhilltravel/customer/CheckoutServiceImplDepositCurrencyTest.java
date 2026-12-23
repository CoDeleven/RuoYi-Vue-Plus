package com.boxhilltravel.customer;

import com.boxhilltravel.core.config.DepositProperties;
import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysTour;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryActivityMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.customer.domain.bo.CheckoutQuoteBo;
import com.boxhilltravel.customer.domain.vo.CheckoutQuoteVo;
import com.boxhilltravel.customer.service.IHolidaysTourCustomerService;
import com.boxhilltravel.customer.service.impl.CheckoutServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.dromara.common.core.exception.ServiceException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * #230: the configured default deposit (boxhilltravel.deposit.per-person-amount) is denominated
 * in USD. A tour priced in another currency, with no tour-specific override, must not silently be
 * offered that same number as if it were in its own currency.
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class CheckoutServiceImplDepositCurrencyTest {

    @Mock
    private IHolidaysTourCustomerService tourCustomerService;
    @Mock
    private HolidaysTourMapper tourMapper;
    @Mock
    private HolidaysDepartureMapper departureMapper;
    @Mock
    private HolidaysTourItineraryMapper itineraryMapper;
    @Mock
    private HolidaysTourItineraryActivityMapper activityMapper;

    private CheckoutServiceImpl service;

    @BeforeEach
    void setUp() {
        DepositProperties depositProperties = new DepositProperties();
        depositProperties.setPerPersonAmount(new BigDecimal("500"));
        depositProperties.setBalanceDueDaysBeforeDeparture(60);
        service = new CheckoutServiceImpl(tourCustomerService, tourMapper, departureMapper,
            itineraryMapper, activityMapper, depositProperties);
    }

    private HolidaysTour tour(String currency, BigDecimal depositOverride) {
        HolidaysTour tour = new HolidaysTour();
        tour.setId(1L);
        tour.setStatus(1L);
        tour.setCurrency(currency);
        tour.setDepositPerPerson(depositOverride);
        tour.setSalePrice(new BigDecimal("1000.00"));
        tour.setName("Test tour");
        return tour;
    }

    private HolidaysDeparture departure() {
        HolidaysDeparture departure = new HolidaysDeparture();
        departure.setId(2L);
        departure.setTourId(1L);
        departure.setStatus(1);
        departure.setDepartureDate(LocalDate.now().plusDays(120));
        departure.setAvailableCount(10L);
        departure.setSalePrice(new BigDecimal("1000.00"));
        return departure;
    }

    private CheckoutQuoteBo bo() {
        CheckoutQuoteBo bo = new CheckoutQuoteBo();
        bo.setTourId(1L);
        bo.setDepartureId(2L);
        bo.setTravelerCount(2);
        return bo;
    }

    @Test
    void refusesTheDepositOnANonUsdTourWithNoOverride() {
        when(tourMapper.selectById(1L)).thenReturn(tour("AUD", null));
        when(departureMapper.selectById(2L)).thenReturn(departure());

        CheckoutQuoteVo vo = service.quote(bo());

        assertFalse(vo.getDepositEligible(), "AUD tour with no per-tour deposit override must not get the USD default deposit");
    }

    @Test
    void offersTheDepositOnAUsdTour() {
        when(tourMapper.selectById(1L)).thenReturn(tour("USD", null));
        when(departureMapper.selectById(2L)).thenReturn(departure());

        CheckoutQuoteVo vo = service.quote(bo());

        assertTrue(vo.getDepositEligible());
    }

    @Test
    void offersTheDepositOnANonUsdTourWithATourSpecificOverride() {
        when(tourMapper.selectById(1L)).thenReturn(tour("AUD", new BigDecimal("700")));
        when(departureMapper.selectById(2L)).thenReturn(departure());

        CheckoutQuoteVo vo = service.quote(bo());

        assertTrue(vo.getDepositEligible(), "a tour-specific override is trusted regardless of currency");
    }

    @Test
    void refusesNewBookingsOnASalesClosedDeparture() {
        when(tourMapper.selectById(1L)).thenReturn(tour("USD", null));
        HolidaysDeparture departure = departure();
        departure.setSalesClosed(true);
        when(departureMapper.selectById(2L)).thenReturn(departure);

        assertThrows(ServiceException.class, () -> service.quote(bo()),
            "a sales-closed departure must refuse new bookings even though status is still bookable (#238 B1)");
    }
}
