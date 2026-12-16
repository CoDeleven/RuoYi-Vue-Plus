package com.boxhilltravel.core.mapper;

import com.boxhilltravel.core.domain.HolidaysOrderTraveler;
import com.boxhilltravel.core.domain.vo.HolidaysOrderTravelerVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.dromara.common.mybatis.core.mapper.BaseMapperPlus;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Order traveller mapper.
 */
public interface HolidaysOrderTravelerMapper extends BaseMapperPlus<HolidaysOrderTraveler, HolidaysOrderTravelerVo> {

    /** Per-order count of travellers missing a passport number or expiry date, for the admin
     * order list's "passport complete" flag (#134). An order with no row here has no travellers
     * yet and should also show as incomplete. Each row has keys {@code orderId}, {@code missing}. */
    @Select("<script>SELECT order_id AS orderId, "
        + "SUM(CASE WHEN passport_number IS NULL OR passport_number = '' OR passport_expiry_date IS NULL THEN 1 ELSE 0 END) AS missing "
        + "FROM holidays_order_traveler WHERE order_id IN "
        + "<foreach collection='orderIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
        + "GROUP BY order_id</script>")
    List<Map<String, Object>> selectPassportCompletenessByOrderIds(@Param("orderIds") Collection<Long> orderIds);
}
