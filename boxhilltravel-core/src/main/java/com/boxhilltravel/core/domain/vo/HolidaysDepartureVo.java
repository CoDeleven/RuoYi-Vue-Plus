package com.boxhilltravel.core.domain.vo;

import com.boxhilltravel.core.domain.HolidaysDeparture;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Tour departure view object.
 */
@Data
@AutoMapper(target = HolidaysDeparture.class)
public class HolidaysDepartureVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long tourId;

    private LocalDate departureDate;

    private LocalDate returnDate;

    private Long durationDays;

    private Integer departureType;

    private Long maxCapacity;

    private Long minCapacity;

    private Long bookedCount;

    private Long availableCount;

    private BigDecimal basePrice;

    private BigDecimal salePrice;

    private BigDecimal discountRate;

    private Integer status;

    private Boolean salesClosed;

    private String remark;

    /** Not mapped from the entity; set by the service for GET /{id} only, so the admin can warn
     * before deleting or cancelling a departure that already has bookings (#152 B4). */
    private Long activeOrderCount;

    private Long activeTravelerCount;

    /** Not mapped from the entity; set by the service on list and detail. Seats from orders that
     * have received money (PAID, CONFIRMED, COMPLETED, DEPOSIT_PAID) (#238 review item 17). */
    private Long paidTravelerCount;

    /** Seats held by a booking still awaiting its first payment (PENDING_PAYMENT), out of the
     * same {@code bookedCount} total, counted separately from {@link #paidTravelerCount}. */
    private Long heldUnpaidTravelerCount;

}
