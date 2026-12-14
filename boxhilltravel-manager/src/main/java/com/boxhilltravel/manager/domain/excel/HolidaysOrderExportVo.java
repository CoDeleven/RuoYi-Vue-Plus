package com.boxhilltravel.manager.domain.excel;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.dromara.common.excel.annotation.ExcelDictFormat;
import org.dromara.common.excel.convert.ExcelDictConvert;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Order export row. Columns mirror what the plus-ui "Export list" button used to build
 * client-side, gated separately behind {@code boxhilltravel_manager:order:export} so that
 * holding {@code boxhilltravel_manager:order:list} alone does not let someone bulk-export
 * customer PII.
 */
@Data
@NoArgsConstructor
public class HolidaysOrderExportVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @ExcelProperty(value = "Order No")
    private String orderNo;

    @ExcelProperty(value = "Tour")
    private String tourName;

    @ExcelProperty(value = "Departure")
    private LocalDate departureDate;

    @ExcelProperty(value = "Return")
    private LocalDate returnDate;

    @ExcelProperty(value = "Email")
    private String customerEmail;

    @ExcelProperty(value = "Username")
    private String customerUsername;

    @ExcelProperty(value = "Contact")
    private String contactName;

    @ExcelProperty(value = "Contact phone")
    private String contactPhone;

    @ExcelProperty(value = "Travellers")
    private Integer travelerCount;

    @ExcelProperty(value = "Currency", converter = ExcelDictConvert.class)
    @ExcelDictFormat(dictType = "holidays_currency_unit")
    private String currency;

    @ExcelProperty(value = "Total amount")
    private BigDecimal totalAmount;

    @ExcelProperty(value = "Paid")
    private BigDecimal paidAmount;

    @ExcelProperty(value = "Refunded")
    private BigDecimal refundedAmount;

    @ExcelProperty(value = "Status")
    private String statusLabel;

    @ExcelProperty(value = "Created")
    private LocalDateTime createTime;

}
