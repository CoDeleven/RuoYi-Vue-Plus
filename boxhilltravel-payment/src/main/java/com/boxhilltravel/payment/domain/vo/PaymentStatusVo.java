package com.boxhilltravel.payment.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Customer payment status response.
 */
@Data
public class PaymentStatusVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long orderId;

    private Integer orderStatus;

    private String paymentStatus;

    private BigDecimal paidAmount;

    private BigDecimal refundedAmount;

    private String currency;

    private LocalDateTime paymentDeadline;

    /** FULL | DEPOSIT | BALANCE | AMENDMENT - which payment {@code paymentStatus} describes
     * (#227): an outstanding booking-change amendment if there is one, else the order's current
     * payment. Lets the Stripe return page confirm the right payment without re-deriving it from
     * {@code session_id} itself. */
    private String paymentType;

    private Long paymentId;

    private String stripeCheckoutSessionId;

}
