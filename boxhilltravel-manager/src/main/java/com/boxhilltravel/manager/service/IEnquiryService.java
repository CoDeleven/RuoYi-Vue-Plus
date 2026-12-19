package com.boxhilltravel.manager.service;

import com.boxhilltravel.manager.domain.bo.ConvertEnquiryToOrderBo;
import com.boxhilltravel.manager.domain.bo.EnquiryAssignBo;
import com.boxhilltravel.manager.domain.bo.EnquiryBo;
import com.boxhilltravel.manager.domain.bo.EnquiryNoteBo;
import com.boxhilltravel.manager.domain.bo.EnquiryStatusBo;
import com.boxhilltravel.manager.domain.bo.EnquiryUpdateBo;
import com.boxhilltravel.manager.domain.vo.ConvertToOrderResultVo;
import com.boxhilltravel.manager.domain.vo.EnquiryDetailVo;
import com.boxhilltravel.manager.domain.vo.EnquiryListVo;
import com.boxhilltravel.manager.domain.vo.EnquirySummaryVo;
import com.boxhilltravel.manager.domain.vo.StaffOptionVo;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;

import java.util.List;

/**
 * Admin tailor-made enquiry pipeline API (#142 1.4).
 */
public interface IEnquiryService {

    PageResult<EnquiryListVo> queryPageList(EnquiryBo bo, PageQuery pageQuery);

    EnquirySummaryVo querySummary(EnquiryBo bo);

    EnquiryDetailVo queryById(Long id);

    void updateStatus(Long id, EnquiryStatusBo bo);

    void assign(Long id, Long assigneeId);

    void bulkAssign(EnquiryAssignBo bo);

    void update(Long id, EnquiryUpdateBo bo);

    void addNote(Long id, EnquiryNoteBo bo);

    ConvertToOrderResultVo convertToOrder(Long id, ConvertEnquiryToOrderBo bo);

    List<StaffOptionVo> staffOptions();

}
