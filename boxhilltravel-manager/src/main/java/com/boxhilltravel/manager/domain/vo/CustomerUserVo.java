package com.boxhilltravel.manager.domain.vo;

import lombok.Data;
import org.dromara.common.translation.annotation.Translation;
import org.dromara.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Customer user manager list view object.
 */
@Data
public class CustomerUserVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long userId;

    private String userName;

    private String nickName;

    private String userType;

    private String email;

    private String phoneNumber;

    @Translation(type = TransConstant.OSS_ID_TO_URL)
    private Long avatar;

    private String avatarUrl;

    private String profileNickname;

    private String contactEmail;

    private String contactPhone;

    private String preferredContactMethod;

    private String status;

    private String loginIp;

    private LocalDateTime loginDate;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /** How many bookings this customer has made, paid or not (#152 B12). */
    private Long orderCount;

    /** Sum of {@code paid_amount} per currency across all of this customer's orders (#152 B12).
     * Kept per currency rather than a single total: a customer can have orders priced in
     * different currencies, and summing them together would be meaningless. */
    private Map<String, BigDecimal> paidTotals;

    private LocalDateTime lastOrderTime;

}
