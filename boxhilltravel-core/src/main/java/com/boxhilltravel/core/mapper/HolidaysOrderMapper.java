package com.boxhilltravel.core.mapper;

import com.boxhilltravel.core.domain.HolidaysOrder;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.dromara.common.mybatis.core.mapper.BaseMapperPlus;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Order mapper.
 */
public interface HolidaysOrderMapper extends BaseMapperPlus<HolidaysOrder, HolidaysOrderVo> {

    /**
     * Locks an order while its reservation, payment, or refund state is changed.
     * Must be called inside a transaction.
     *
     * @param id order ID
     * @return locked order, or null
     */
    default HolidaysOrder selectByIdForUpdate(Long id) {
        return selectOne(Wrappers.lambdaQuery(HolidaysOrder.class)
            .eq(HolidaysOrder::getId, id).last("FOR UPDATE"));
    }

    /** Per-customer booking counts for the admin customer list (#152 B12). Each row has keys
     * {@code customerUserId}, {@code orderCount}, {@code paidTotal}, {@code lastOrderTime}. */
    @Select("<script>SELECT customer_user_id AS customerUserId, COUNT(*) AS orderCount, "
        + "COALESCE(SUM(paid_amount), 0) AS paidTotal, MAX(create_time) AS lastOrderTime "
        + "FROM holidays_order WHERE customer_user_id IN "
        + "<foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
        + "GROUP BY customer_user_id</script>")
    List<Map<String, Object>> selectOrderStatsByCustomerIds(@Param("userIds") Collection<Long> userIds);
}
