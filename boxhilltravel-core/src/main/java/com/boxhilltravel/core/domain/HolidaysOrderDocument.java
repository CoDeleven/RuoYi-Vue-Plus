package com.boxhilltravel.core.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * A voucher or travel document (e-ticket, visa letter, etc.) attached to an order (#124), stored
 * via sys_oss.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("holidays_order_document")
public class HolidaysOrderDocument extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long ossId;

    private String label;

    private String documentType;

}
