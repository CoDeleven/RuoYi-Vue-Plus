package com.boxhilltravel.core.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * One customer-visible row of an order's change history (#227), shown on the website's order
 * detail / My bookings pages. Deliberately a separate, narrower shape than
 * {@link HolidaysOrderEventVo} (the admin history row): only a whitelisted subset of
 * {@code holidays_order_event} rows are ever mapped into this, with {@code description} always a
 * fixed, purpose-written sentence rather than the raw internal {@code note} - some internal notes
 * include asides meant for staff only (e.g. "please confirm the room arrangement with the
 * customer"), and no actor is exposed.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomerSafeOrderEventVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String eventType;

    private String description;

    private LocalDateTime createTime;

}
