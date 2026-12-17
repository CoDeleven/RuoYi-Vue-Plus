package com.boxhilltravel.core.util;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.mapper.HolidaysOrderMapper;
import org.dromara.common.core.exception.ServiceException;
import org.springframework.dao.DuplicateKeyException;

import java.security.SecureRandom;

/**
 * Generates and assigns {@code holidays_order.order_no} (same format and collision handling as
 * the customer checkout flow), for callers that insert an order outside of checkout - currently
 * only the tailor-made enquiry-to-order conversion (#142).
 */
public final class OrderNoGenerator {

    // Uppercase letters and digits without easily-confused characters (0/O, 1/I/L, 5/S, 2/Z, 8/B)
    private static final String ALPHABET = "34679ACDEFGHJKMNPQRTUVWXY";
    private static final int LENGTH = 6;
    private static final int MAX_ATTEMPTS = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private OrderNoGenerator() {
    }

    /** Assigns a fresh, unique order number to {@code order} and inserts it, retrying on a
     * concurrent collision. */
    public static void insertWithUniqueNo(HolidaysOrderMapper orderMapper, HolidaysOrder order) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            order.setOrderNo(generate(orderMapper));
            try {
                orderMapper.insert(order);
                return;
            } catch (DuplicateKeyException ignored) {
                // order_no collided with a concurrent insert; try again with a fresh one
            }
        }
        throw new ServiceException("Could not generate a unique booking reference. Please try again.");
    }

    private static String generate(HolidaysOrderMapper orderMapper) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String candidate = "BH-" + randomSuffix();
            if (orderMapper.selectCount(Wrappers.lambdaQuery(HolidaysOrder.class)
                .eq(HolidaysOrder::getOrderNo, candidate)) == 0) {
                return candidate;
            }
        }
        throw new ServiceException("Could not generate a unique booking reference. Please try again.");
    }

    private static String randomSuffix() {
        StringBuilder suffix = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            suffix.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return suffix.toString();
    }

}
