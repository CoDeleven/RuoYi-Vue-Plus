package com.boxhilltravel.manager.service;

import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import com.boxhilltravel.core.domain.bo.CustomerContactUsReplyBo;
import com.boxhilltravel.core.domain.vo.CustomerContactUsVo;
import com.boxhilltravel.core.domain.vo.HolidaysContactUsReplyVo;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.mybatis.core.page.PageQuery;

import java.util.Collection;
import java.util.List;

/**
 * Customer contact us manage service.
 */
public interface ICustomerContactUsManageService {

    CustomerContactUsVo queryById(Long id);

    PageResult<CustomerContactUsVo> queryPageList(CustomerContactUsBo bo, PageQuery pageQuery);

    Boolean updateReadStatus(Long id, Integer readStatus);

    /** @param handleStatus 0 new, 1 in progress, 2 resolved (#152 B11). */
    Boolean updateHandleStatus(Long id, Integer handleStatus);

    /** @param assigneeId staff member id, or null to unassign (#152 B11). */
    Boolean assignTo(Long id, Long assigneeId);

    /** @param staffNote internal note, never shown or emailed to the customer (#152 B11). */
    Boolean updateStaffNote(Long id, String staffNote);

    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);

    void sendReply(Long id, CustomerContactUsReplyBo bo);

    List<HolidaysContactUsReplyVo> listReplies(Long id);
}
