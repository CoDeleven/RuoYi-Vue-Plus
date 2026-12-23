package com.boxhilltravel.core.domain.bo;

import com.boxhilltravel.core.domain.HolidaysOrder;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * Order query business object.
 */
@Data
@AutoMapper(target = HolidaysOrder.class, reverseConvertGenerate = false)
public class HolidaysOrderBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String orderNo;

    private String customerKeyword;

    private String tourName;

    private Integer status;

    /** When true and {@link #status} is not set, excludes cancelled/abandoned orders (status 4)
     * from the list so staff aren't wading through checkout abandonments by default (#152 B13). */
    private Boolean excludeAbandoned;

    /** Departure-date range filter, inclusive (#134). */
    private LocalDate fromDepartureDate;

    private LocalDate toDepartureDate;

    /** Filters to deposit-paid orders whose balance is due soon or already overdue; null/blank
     * means no balance-specific filter. One of {@code DUE_SOON} or {@code OVERDUE} (#136). */
    private String balanceFilter;

    /** STANDARD | TAILOR_MADE; null/blank means no filter (#142). */
    private String orderType;

    /** Filters by the order's structured contact details (#238 B11). */
    private String contactPreferredMethod;

    private String contactMessagingApp;

    private Map<String, Object> params = new HashMap<>();

}
