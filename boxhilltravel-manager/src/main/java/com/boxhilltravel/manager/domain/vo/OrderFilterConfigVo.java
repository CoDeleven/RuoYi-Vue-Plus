package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * Server-side values the order list's balance filter needs to match the backend exactly, instead
 * of the admin hard-coding its own copy of the same number (#230).
 */
@Data
public class OrderFilterConfigVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** How many days ahead of its due date a balance counts as "due soon", see
     * {@code holidays.deposit.first-reminder-days}. */
    private int balanceDueSoonWindowDays;

}
