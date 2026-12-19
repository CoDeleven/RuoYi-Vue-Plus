package com.boxhilltravel.payment;

import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.mapper.HolidaysDepartureMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import com.boxhilltravel.core.mapper.HolidaysOrderPaymentMapper;
import com.boxhilltravel.payment.config.StripeProperties;
import com.boxhilltravel.payment.service.StripeCurrencyResolver;
import com.boxhilltravel.payment.service.StripePaymentService;
import com.stripe.StripeClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Clock;
import java.time.ZoneId;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/** #142: a TAILOR_MADE order has no departure, so a seat release/reserve must be a no-op rather
 * than touching an unrelated departure row. */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class StripePaymentServiceTailorMadeTest {

    @Mock
    private StripeProperties properties;
    @Mock
    private StripeCurrencyResolver currencyResolver;
    @Mock
    private HolidaysOrderMapper orderMapper;
    @Mock
    private HolidaysOrderPaymentMapper paymentMapper;
    @Mock
    private HolidaysDepartureMapper departureMapper;

    private StripePaymentService service;

    @BeforeEach
    void setUp() {
        ObjectProvider<StripeClient> stripeClientProvider = mock(ObjectProvider.class);
        Clock clock = Clock.fixed(java.time.Instant.parse("2026-12-17T00:00:00Z"), ZoneId.of("UTC"));
        service = new StripePaymentService(properties, stripeClientProvider, currencyResolver, orderMapper, paymentMapper, departureMapper, clock);
    }

    @Test
    void releaseSeatsIsANoOpWithNoDeparture() {
        HolidaysOrder order = new HolidaysOrder();
        order.setDepartureId(null);
        order.setTravelerCount(2);

        service.releaseSeats(order);

        verifyNoInteractions(departureMapper);
    }

    @Test
    void reserveSeatsIfAvailableIsANoOpWithNoDeparture() {
        HolidaysOrder order = new HolidaysOrder();
        order.setDepartureId(null);
        order.setTravelerCount(2);

        boolean reserved = service.reserveSeatsIfAvailable(order);

        org.junit.jupiter.api.Assertions.assertTrue(reserved, "nothing to reserve, so it should report success");
        verifyNoInteractions(departureMapper);
    }

}
