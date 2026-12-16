package com.boxhilltravel.core.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * A "forgot password" reset link (#124). Only a hash of the token is stored, so a copy of this
 * table never hands out a usable reset link.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("customer_password_reset_token")
public class CustomerPasswordResetToken extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String tokenHash;

    private LocalDateTime expireTime;

    private LocalDateTime usedTime;

}
