package com.boxhilltravel.customer;

import com.boxhilltravel.customer.domain.bo.CreateOrderBo;
import com.boxhilltravel.customer.service.impl.CheckoutServiceImpl;
import com.boxhilltravel.customer.service.impl.CustomerOrderServiceImpl;
import com.boxhilltravel.payment.service.StripePaymentService;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.system.service.ISysUserService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/** #152 B7: a passport that expires before the trip is back makes the itinerary unbookable. */
@Tag("dev")
class CustomerOrderPassportValidationTest {

    private final CustomerOrderServiceImpl service = new CustomerOrderServiceImpl(
        mock(CheckoutServiceImpl.class), mock(ISysUserService.class), null, null, null, null, null, null, null, null, null,
        mock(StripePaymentService.class), null, null, null, null);

    @Test
    void rejectsAPassportThatExpiresBeforeTheReturnDate() {
        CreateOrderBo.TravelerBo traveler = new CreateOrderBo.TravelerBo();
        traveler.setPassportExpiryDate(LocalDate.of(2026, 1, 1));
        LocalDate returnDate = LocalDate.of(2026, 3, 1);

        assertThrows(ServiceException.class, () ->
            ReflectionTestUtils.invokeMethod(service, "validatePassportExpiry", List.of(traveler), returnDate));
    }

    @Test
    void acceptsAPassportThatExpiresAfterTheReturnDate() {
        CreateOrderBo.TravelerBo traveler = new CreateOrderBo.TravelerBo();
        traveler.setPassportExpiryDate(LocalDate.of(2027, 1, 1));
        LocalDate returnDate = LocalDate.of(2026, 3, 1);

        assertDoesNotThrow(() ->
            ReflectionTestUtils.invokeMethod(service, "validatePassportExpiry", List.of(traveler), returnDate));
    }

    @Test
    void acceptsAPassportThatExpiresExactlyOnTheReturnDate() {
        CreateOrderBo.TravelerBo traveler = new CreateOrderBo.TravelerBo();
        LocalDate returnDate = LocalDate.of(2026, 3, 1);
        traveler.setPassportExpiryDate(returnDate);

        assertDoesNotThrow(() ->
            ReflectionTestUtils.invokeMethod(service, "validatePassportExpiry", List.of(traveler), returnDate));
    }
}
