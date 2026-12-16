package com.boxhilltravel.core.constant;

import org.dromara.common.core.exception.ServiceException;

import java.util.Arrays;

/**
 * {@code holidays_order.status}. One place for the status codes, which used to be duplicated as
 * raw ints across several classes and the website (#134).
 */
public enum OrderStatus {

    PENDING_PAYMENT(0),
    PAID(1),
    CONFIRMED(2),
    COMPLETED(3),
    CANCELLED(4),
    REFUNDED(5);

    private final int code;

    OrderStatus(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static OrderStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
            .filter(status -> status.code == code)
            .findFirst()
            .orElseThrow(() -> new ServiceException("Unknown order status: " + code));
    }

    public boolean is(Integer code) {
        return code != null && this.code == code;
    }
}
