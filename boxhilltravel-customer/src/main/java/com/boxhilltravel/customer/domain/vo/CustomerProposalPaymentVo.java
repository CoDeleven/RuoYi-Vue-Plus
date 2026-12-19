package com.boxhilltravel.customer.domain.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Server-computed payment preview for a proposal version (#142 Step 2.4) - never trust the client. */
@Data
public class CustomerProposalPaymentVo {

    private boolean depositAllowed;

    private BigDecimal depositNow;

    private BigDecimal fullNow;

    private BigDecimal balance;

    private LocalDate balanceDueDate;

}
