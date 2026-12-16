package com.boxhilltravel.manager.service;

import com.boxhilltravel.core.domain.bo.CancellationQuoteBo;
import com.boxhilltravel.core.domain.bo.HolidaysOrderBo;
import com.boxhilltravel.core.domain.vo.CancellationQuoteVo;
import com.boxhilltravel.core.domain.vo.HolidaysOrderVo;
import com.boxhilltravel.manager.domain.excel.HolidaysOrderExportVo;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;

import java.util.List;

/**
 * Order manager service.
 */
public interface IHolidaysOrderService {

    PageResult<HolidaysOrderVo> queryPageList(HolidaysOrderBo bo, PageQuery pageQuery);

    HolidaysOrderVo queryById(Long id);

    Boolean markCompleted(Long id);

    /** @param force skips the return-date-has-passed check (#152 B5). */
    Boolean markCompleted(Long id, boolean force);

    /** Completes paid/confirmed orders whose return date is more than {@code daysAfterReturn}
     * days ago, so reviews become possible without a manual click (#152 B5).
     *
     * @return how many orders were completed */
    int autoCompleteEligibleOrders(int daysAfterReturn);

    /**
     * Rows for the order CSV/Excel export, gated separately behind {@code boxhilltravel_manager:order:export}.
     * Capped defensively so a single export can't pull an unbounded number of rows.
     */
    List<HolidaysOrderExportVo> queryExportList(HolidaysOrderBo bo);

    /** Previews a cancellation charge/refund for this order (#158). Read-only: nothing is
     * charged, refunded or saved. */
    CancellationQuoteVo quoteCancellation(Long id, CancellationQuoteBo bo);

}
