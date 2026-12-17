package com.boxhilltravel.manager.domain.vo;

import lombok.Data;

/**
 * Result of converting an enquiry to an order (#142 1.5).
 */
@Data
public class ConvertToOrderResultVo {

    private Long orderId;

    private String orderNo;

}
