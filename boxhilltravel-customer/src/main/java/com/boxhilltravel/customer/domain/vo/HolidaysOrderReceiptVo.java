package com.boxhilltravel.customer.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Payment receipt data for an order (#124). The website renders this into a printable page,
 * the same way it already renders the printable itinerary.
 */
@Data
public class HolidaysOrderReceiptVo {

    private String receiptNumber;

    private String orderNo;

    private String paymentNo;

    private LocalDateTime paidTime;

    private String paymentMethod;

    private String currency;

    private BigDecimal amountPaid;

    private BigDecimal refundedAmount;

    private String tourName;

    private String tourCode;

    private LocalDate departureDate;

    private LocalDate returnDate;

    private Integer travelerCount;

    private String billedToName;

    private String billedToEmail;

    private LocalDateTime generatedAt;

}
