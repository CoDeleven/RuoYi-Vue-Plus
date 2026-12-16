package com.boxhilltravel.payment.domain.vo;

import lombok.Data;
import org.dromara.common.translation.annotation.Translation;
import org.dromara.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Refund response.
 */
@Data
public class RefundVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long orderId;

    private String stripeRefundId;

    private BigDecimal amount;

    private String currency;

    private String status;

    private String reason;

    private Long createBy;

    /** Who in the admin requested this refund (#152 B10). Stripe-initiated or system-recovered
     * refunds have no operator, so this is left blank for those. */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "createBy")
    private String createByName;

    private LocalDateTime createTime;

}
