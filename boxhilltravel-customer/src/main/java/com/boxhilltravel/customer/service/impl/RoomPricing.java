package com.boxhilltravel.customer.service.impl;

import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Twin-share room pricing rules.
 * <p>
 * Prices are per person, twin share. Each single room adds the tour's single supplement.
 * If the travellers left after single rooms are odd, the unpaired traveller is a guaranteed
 * room share: BoxHillTravel pairs them with a same-gender traveller at no extra cost.
 */
public final class RoomPricing {

    public static final Set<String> GENDERS = Set.of("MALE", "FEMALE", "OTHER");

    private RoomPricing() {
    }

    /**
     * Result of the room pricing calculation.
     *
     * @param singleRooms            validated number of single rooms
     * @param roomShare              whether one traveller is a guaranteed room share
     * @param singleSupplement       supplement per single room (null when the tour has none configured and no single rooms were requested)
     * @param tourAmount             travellers x per-person price
     * @param singleSupplementAmount singleRooms x singleSupplement
     */
    public record Result(int singleRooms, boolean roomShare, BigDecimal singleSupplement,
                         BigDecimal tourAmount, BigDecimal singleSupplementAmount) {
    }

    /**
     * Calculates tour and single supplement amounts.
     *
     * @param travelerCount    number of travellers (already validated, at least 1)
     * @param singleRooms      requested single rooms; null means 0 (old clients)
     * @param unitPrice        per-person twin-share price, after any existing discount
     * @param singleSupplement supplement per single room from the tour; not discounted
     */
    public static Result calculate(int travelerCount, Integer singleRooms, BigDecimal unitPrice, BigDecimal singleSupplement) {
        int rooms = validateSingleRooms(travelerCount, singleRooms);
        if (rooms > 0 && singleSupplement == null) {
            throw new ServiceException("Single rooms are not available for this tour");
        }
        if (singleSupplement != null && singleSupplement.signum() < 0) {
            throw new ServiceException("Single supplement is not configured correctly");
        }
        BigDecimal price = unitPrice == null ? BigDecimal.ZERO : unitPrice;
        BigDecimal tourAmount = price.multiply(BigDecimal.valueOf(travelerCount));
        BigDecimal supplementAmount = rooms == 0
            ? BigDecimal.ZERO
            : singleSupplement.multiply(BigDecimal.valueOf(rooms));
        return new Result(rooms, isRoomShare(travelerCount, rooms), singleSupplement, tourAmount, supplementAmount);
    }

    /**
     * Validates 0 &lt;= singleRooms &lt;= travelerCount; null is treated as 0.
     */
    public static int validateSingleRooms(int travelerCount, Integer singleRooms) {
        int rooms = singleRooms == null ? 0 : singleRooms;
        if (rooms < 0) {
            throw new ServiceException("Single rooms cannot be negative");
        }
        if (rooms > travelerCount) {
            throw new ServiceException("Single rooms cannot exceed the number of travelers");
        }
        return rooms;
    }

    /**
     * Room share is needed when the travellers not in single rooms are odd.
     */
    public static boolean isRoomShare(int travelerCount, int singleRooms) {
        return (travelerCount - singleRooms) % 2 == 1;
    }

    /**
     * Normalises a gender value to MALE / FEMALE / OTHER, or null when blank.
     */
    public static String normalizeGender(String gender) {
        if (StringUtils.isBlank(gender)) {
            return null;
        }
        String value = gender.trim().toUpperCase(Locale.ROOT);
        if (!GENDERS.contains(value)) {
            throw new ServiceException("Gender must be MALE, FEMALE or OTHER");
        }
        return value;
    }

    /**
     * When a traveller shares a room, at least one traveller must state a gender so we can pair them.
     */
    public static void validateRoomShareGender(boolean roomShare, Collection<String> genders) {
        if (!roomShare) {
            return;
        }
        boolean anyGender = genders != null && genders.stream()
            .filter(Objects::nonNull)
            .map(RoomPricing::normalizeGender)
            .anyMatch(Objects::nonNull);
        if (!anyGender) {
            throw new ServiceException("Please tell us the gender of the traveler sharing a room so we can pair them");
        }
    }

}
