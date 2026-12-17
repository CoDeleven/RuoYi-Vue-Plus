package com.boxhilltravel.customer.service.impl;

import com.boxhilltravel.core.domain.HolidaysDeparture;
import com.boxhilltravel.core.domain.HolidaysTour;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryActivityMapper;
import com.boxhilltravel.core.mapper.HolidaysTourItineraryMapper;
import com.boxhilltravel.core.mapper.HolidaysTourMapper;
import com.boxhilltravel.core.util.RoomPricing;
import com.boxhilltravel.customer.domain.bo.CheckoutQuoteBo;
import com.boxhilltravel.customer.domain.bo.CreateOrderBo;
import com.boxhilltravel.customer.domain.vo.CheckoutQuoteVo;
import com.boxhilltravel.customer.domain.vo.QuoteLineItemVo;
import com.boxhilltravel.customer.service.IHolidaysTourCustomerService;
import org.dromara.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Twin-share pricing, single supplement and room-share rules. */
@Tag("dev")
class RoomPricingTest {

    private static final BigDecimal PRICE = new BigDecimal("2000.00");
    private static final BigDecimal SUPPLEMENT = new BigDecimal("490.00");

    @ParameterizedTest(name = "{0} travellers, {1} singles -> roomShare={2}, supplement={3}, tour={4}")
    @CsvSource({
        // travellers, singles, roomShare, supplementAmount, tourAmount
        "1, 0, true,  0.00,    2000.00",
        "1, 1, false, 490.00,  2000.00",
        "2, 0, false, 0.00,    4000.00",
        "2, 1, true,  490.00,  4000.00",
        "2, 2, false, 980.00,  4000.00",
        "3, 0, true,  0.00,    6000.00",
        "3, 1, false, 490.00,  6000.00",
        "4, 0, false, 0.00,    8000.00",
        "5, 2, true,  980.00,  10000.00",
    })
    void calculatesSupplementAndRoomShare(int travellers, int singles, boolean roomShare,
                                          BigDecimal supplementAmount, BigDecimal tourAmount) {
        RoomPricing.Result result = RoomPricing.calculate(travellers, singles, PRICE, SUPPLEMENT);
        assertEquals(singles, result.singleRooms());
        assertEquals(roomShare, result.roomShare());
        assertEquals(0, supplementAmount.compareTo(result.singleSupplementAmount()));
        assertEquals(0, tourAmount.compareTo(result.tourAmount()));
    }

    @Test
    void missingSingleRoomsMeansZeroForOldClients() {
        RoomPricing.Result result = RoomPricing.calculate(2, null, PRICE, SUPPLEMENT);
        assertEquals(0, result.singleRooms());
        assertFalse(result.roomShare());
        assertEquals(0, BigDecimal.ZERO.compareTo(result.singleSupplementAmount()));
        assertEquals(0, new BigDecimal("4000.00").compareTo(result.tourAmount()));
    }

    @Test
    void rejectsNegativeAndOversizedSingleRooms() {
        assertThrows(ServiceException.class, () -> RoomPricing.calculate(2, -1, PRICE, SUPPLEMENT));
        assertThrows(ServiceException.class, () -> RoomPricing.calculate(2, 3, PRICE, SUPPLEMENT));
    }

    @Test
    void rejectsSingleRoomsWhenTourHasNoSupplement() {
        assertThrows(ServiceException.class, () -> RoomPricing.calculate(2, 1, PRICE, null));
        RoomPricing.Result result = RoomPricing.calculate(2, 0, PRICE, null);
        assertEquals(0, BigDecimal.ZERO.compareTo(result.singleSupplementAmount()));
    }

    @Test
    void roomShareRequiresAtLeastOneGender() {
        assertThrows(ServiceException.class, () -> RoomPricing.validateRoomShareGender(true, Arrays.asList(null, " ")));
        assertDoesNotThrow(() -> RoomPricing.validateRoomShareGender(true, Arrays.asList(null, "female")));
        assertDoesNotThrow(() -> RoomPricing.validateRoomShareGender(false, Arrays.asList(null, null)));
        assertThrows(ServiceException.class, () -> RoomPricing.validateRoomShareGender(true, List.of("unknown")));
        assertEquals("MALE", RoomPricing.normalizeGender(" male "));
        assertNull(RoomPricing.normalizeGender(""));
    }

    @Test
    void quoteAppliesDiscountToPerPersonPriceOnlyAndAddsSupplementLine() {
        CheckoutServiceImpl service = checkoutService(new BigDecimal("2500.00"), new BigDecimal("2000.00"));
        CheckoutQuoteBo bo = quoteBo(3, 1);

        CheckoutQuoteVo quote = service.quote(bo);

        // discounted sale price 2000 per person, supplement 490 not discounted
        assertEquals(0, new BigDecimal("2000.00").compareTo(quote.getUnitPrice()));
        assertEquals(0, new BigDecimal("6000.00").compareTo(quote.getTourAmount()));
        assertEquals(0, new BigDecimal("490.00").compareTo(quote.getSingleSupplementAmount()));
        assertEquals(0, new BigDecimal("6490.00").compareTo(quote.getTotalAmount()));
        assertEquals(1, quote.getSingleRooms());
        assertFalse(quote.getRoomShare());
        assertEquals(2, quote.getLineItems().size());
        QuoteLineItemVo supplementLine = quote.getLineItems().get(1);
        assertEquals("SINGLE_SUPPLEMENT", supplementLine.getType());
        assertEquals(1, supplementLine.getQuantity());
    }

    @Test
    void quoteWithoutSingleRoomsIsUnchanged() {
        CheckoutServiceImpl service = checkoutService(new BigDecimal("2000.00"), null);
        CheckoutQuoteVo quote = service.quote(quoteBo(3, null));

        assertEquals(0, new BigDecimal("6000.00").compareTo(quote.getTotalAmount()));
        assertEquals(0, quote.getSingleRooms());
        assertTrue(quote.getRoomShare());
        assertEquals(1, quote.getLineItems().size());
    }

    /**
     * Owner's rule (2026-12-09): the single supplement is never added by default. A solo or
     * odd-numbered booking that does not choose a single room pays twin share only, even when
     * the tour has a supplement configured.
     */
    @ParameterizedTest(name = "{0} travellers, singleRooms={1} -> no supplement")
    @CsvSource({
        "1, ",
        "1, 0",
        "3, ",
        "3, 0",
        "5, 0",
    })
    void soloAndOddBookingsNeverGetTheSupplementByDefault(int travellers, Integer singles) {
        CheckoutQuoteVo quote = checkoutService(new BigDecimal("2000.00"), null).quote(quoteBo(travellers, singles));

        BigDecimal twinShareOnly = new BigDecimal("2000.00").multiply(BigDecimal.valueOf(travellers));
        assertEquals(0, twinShareOnly.compareTo(quote.getTotalAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(quote.getSingleSupplementAmount()));
        assertEquals(0, quote.getSingleRooms());
        assertTrue(quote.getRoomShare());
        assertTrue(quote.getLineItems().stream().noneMatch(item -> "SINGLE_SUPPLEMENT".equals(item.getType())));
    }

    @Test
    void orderTotalForSoloTravellerOnlyIncludesSupplementWhenSingleRoomChosen() {
        CheckoutServiceImpl service = checkoutService(new BigDecimal("2000.00"), null);

        // the order is priced from this same context (CustomerOrderServiceImpl.create)
        CreateOrderBo sharing = new CreateOrderBo();
        sharing.setTourId(1L);
        sharing.setDepartureId(10L);
        sharing.setTravelerCount(1);
        CheckoutServiceImpl.QuoteContext shared = service.buildQuoteContext(sharing);
        assertEquals(0, new BigDecimal("2000.00").compareTo(shared.totalAmount()));
        assertTrue(shared.roomShare());

        CreateOrderBo ownRoom = new CreateOrderBo();
        ownRoom.setTourId(1L);
        ownRoom.setDepartureId(10L);
        ownRoom.setTravelerCount(1);
        ownRoom.setSingleRooms(1);
        CheckoutServiceImpl.QuoteContext single = service.buildQuoteContext(ownRoom);
        assertEquals(0, new BigDecimal("2490.00").compareTo(single.totalAmount()));
        assertFalse(single.roomShare());
    }

    private static CheckoutQuoteBo quoteBo(int travellers, Integer singles) {
        CheckoutQuoteBo bo = new CheckoutQuoteBo();
        bo.setTourId(1L);
        bo.setDepartureId(10L);
        bo.setTravelerCount(travellers);
        bo.setSingleRooms(singles);
        return bo;
    }

    private static CheckoutServiceImpl checkoutService(BigDecimal basePrice, BigDecimal salePrice) {
        HolidaysTour tour = new HolidaysTour();
        tour.setId(1L);
        tour.setName("Test tour");
        tour.setStatus(1L);
        tour.setCurrency("USD");
        tour.setSingleSupplement(SUPPLEMENT);
        HolidaysDeparture departure = new HolidaysDeparture();
        departure.setId(10L);
        departure.setTourId(1L);
        departure.setStatus(1);
        departure.setDepartureDate(LocalDate.now().plusDays(30));
        departure.setAvailableCount(20L);
        departure.setBasePrice(basePrice);
        departure.setSalePrice(salePrice);

        HolidaysTourMapper tourMapper = mock(HolidaysTourMapper.class);
        HolidaysDepartureMapper departureMapper = mock(HolidaysDepartureMapper.class);
        when(tourMapper.selectById(1L)).thenReturn(tour);
        when(departureMapper.selectById(10L)).thenReturn(departure);
        return new CheckoutServiceImpl(mock(IHolidaysTourCustomerService.class), tourMapper, departureMapper,
            mock(HolidaysTourItineraryMapper.class), mock(HolidaysTourItineraryActivityMapper.class),
            new com.boxhilltravel.core.config.DepositProperties());
    }

}
