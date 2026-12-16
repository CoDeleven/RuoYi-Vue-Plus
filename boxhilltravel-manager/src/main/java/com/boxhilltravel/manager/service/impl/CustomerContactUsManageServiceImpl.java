package com.boxhilltravel.manager.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.HolidaysContactUsReply;
import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import com.boxhilltravel.core.domain.bo.CustomerContactUsReplyBo;
import com.boxhilltravel.core.domain.vo.CustomerContactUsVo;
import com.boxhilltravel.core.domain.vo.HolidaysContactUsReplyVo;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.core.mapper.HolidaysContactUsReplyMapper;
import com.boxhilltravel.manager.service.ICustomerContactUsManageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.common.satoken.utils.LoginHelper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Customer contact us manage service implementation.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class CustomerContactUsManageServiceImpl implements ICustomerContactUsManageService {

    private static final int READ_STATUS_UNREAD = 0;
    private static final int READ_STATUS_READ = 1;
    private static final String SEND_STATUS_SUCCESS = "SUCCESS";
    private static final String SEND_STATUS_FAILED = "FAILED";
    private static final int HANDLE_STATUS_NEW = 0;
    private static final int HANDLE_STATUS_IN_PROGRESS = 1;
    private static final int HANDLE_STATUS_RESOLVED = 2;
    private static final int NOT_DELETED = 0;
    private static final int DELETED = 1;

    private final CustomerContactUsMapper contactUsMapper;
    private final HolidaysContactUsReplyMapper replyMapper;
    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;
    private final ObjectProvider<CustomerContactUsManageServiceImpl> selfProvider;

    @Override
    public CustomerContactUsVo queryById(Long id) {
        if (id == null) {
            throw new ServiceException("Contact us record id is required");
        }
        CustomerContactUsVo vo = contactUsMapper.selectVoOne(Wrappers.lambdaQuery(CustomerContactUs.class)
            .eq(CustomerContactUs::getId, id)
            .eq(CustomerContactUs::getDeleted, NOT_DELETED));
        if (vo == null) {
            throw new ServiceException("Contact us record not found");
        }
        return vo;
    }

    @Override
    public PageResult<CustomerContactUsVo> queryPageList(CustomerContactUsBo bo, PageQuery pageQuery) {
        Page<CustomerContactUsVo> result = contactUsMapper.selectVoPage(pageQuery.build(), buildQueryWrapper(bo));
        return PageResult.build(result.getRecords(), result.getTotal());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateReadStatus(Long id, Integer readStatus) {
        if (id == null) {
            throw new ServiceException("Contact us record id is required");
        }
        int normalized = normalizeReadStatus(readStatus);
        CustomerContactUs existing = contactUsMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("Contact us record not found");
        }
        existing.setReadStatus(normalized);
        existing.setReadTime(normalized == READ_STATUS_READ ? LocalDateTime.now() : null);
        existing.setUpdateTime(LocalDateTime.now());
        return contactUsMapper.updateById(existing) > 0;
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        // Soft delete (#152 B11): a staff member can un-send an accidental removal, and the
        // record stays available if it is ever needed for a dispute or audit.
        return contactUsMapper.update(null, Wrappers.lambdaUpdate(CustomerContactUs.class)
            .set(CustomerContactUs::getDeleted, DELETED)
            .set(CustomerContactUs::getUpdateTime, LocalDateTime.now())
            .in(CustomerContactUs::getId, ids)) > 0;
    }

    @Override
    public Boolean updateHandleStatus(Long id, Integer handleStatus) {
        if (id == null) {
            throw new ServiceException("Contact us record id is required");
        }
        if (handleStatus == null || handleStatus < HANDLE_STATUS_NEW || handleStatus > HANDLE_STATUS_RESOLVED) {
            throw new ServiceException("Invalid contact us handle status");
        }
        return contactUsMapper.update(null, Wrappers.lambdaUpdate(CustomerContactUs.class)
            .set(CustomerContactUs::getHandleStatus, handleStatus)
            .set(CustomerContactUs::getUpdateTime, LocalDateTime.now())
            .eq(CustomerContactUs::getId, id)
            .eq(CustomerContactUs::getDeleted, NOT_DELETED)) > 0;
    }

    @Override
    public Boolean assignTo(Long id, Long assigneeId) {
        if (id == null) {
            throw new ServiceException("Contact us record id is required");
        }
        return contactUsMapper.update(null, Wrappers.lambdaUpdate(CustomerContactUs.class)
            .set(CustomerContactUs::getAssigneeId, assigneeId)
            .set(CustomerContactUs::getUpdateTime, LocalDateTime.now())
            .eq(CustomerContactUs::getId, id)
            .eq(CustomerContactUs::getDeleted, NOT_DELETED)) > 0;
    }

    @Override
    public Boolean updateStaffNote(Long id, String staffNote) {
        if (id == null) {
            throw new ServiceException("Contact us record id is required");
        }
        return contactUsMapper.update(null, Wrappers.lambdaUpdate(CustomerContactUs.class)
            .set(CustomerContactUs::getStaffNote, StringUtils.isBlank(staffNote) ? null : staffNote)
            .set(CustomerContactUs::getUpdateTime, LocalDateTime.now())
            .eq(CustomerContactUs::getId, id)
            .eq(CustomerContactUs::getDeleted, NOT_DELETED)) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sendReply(Long id, CustomerContactUsReplyBo bo) {
        if (id == null) {
            throw new ServiceException("Contact us record id is required");
        }
        CustomerContactUs contactUs = contactUsMapper.selectById(id);
        if (contactUs == null) {
            throw new ServiceException("Contact us record not found");
        }
        if (StringUtils.isBlank(contactUs.getEmailAddress())) {
            throw new ServiceException("This message has no email address to reply to");
        }
        if (!Boolean.TRUE.equals(mailProperties.getEnabled())) {
            throw new ServiceException("Email service is not available");
        }
        String replyFrom = notifyProperties.getReplyFromEmail();
        String subject = "Re: " + StringUtils.blankToDefault(contactUs.getEnquiryType(), "Your enquiry") + " [BoxHillTravel]";
        String html = buildReplyHtml(bo.getReplyBody(), contactUs);

        HolidaysContactUsReply reply = new HolidaysContactUsReply();
        reply.setContactUsId(id);
        reply.setReplyBody(bo.getReplyBody());
        reply.setSentTo(contactUs.getEmailAddress());
        reply.setSentAt(LocalDateTime.now());
        try {
            MailBuilder.of()
                .from(replyFrom)
                .to(contactUs.getEmailAddress())
                .replyTo(replyFrom)
                .subject(subject)
                .html(html)
                .send();
            reply.setSendStatus(SEND_STATUS_SUCCESS);
            replyMapper.insert(reply);
            contactUs.setLastRepliedAt(reply.getSentAt());
            contactUs.setRepliedBy(LoginHelper.getUserId());
            contactUs.setReadStatus(READ_STATUS_READ);
            contactUs.setReadTime(contactUs.getReadTime() == null ? reply.getSentAt() : contactUs.getReadTime());
            if (contactUs.getHandleStatus() == null || HANDLE_STATUS_NEW == contactUs.getHandleStatus()) {
                contactUs.setHandleStatus(HANDLE_STATUS_IN_PROGRESS);
            }
            contactUs.setUpdateTime(LocalDateTime.now());
            contactUsMapper.updateById(contactUs);
        } catch (Exception e) {
            log.warn("Failed to send contact-us reply, contactUsId={}", id, e);
            reply.setSendStatus(SEND_STATUS_FAILED);
            reply.setErrorMessage(StringUtils.substring(e.getMessage(), 0, 500));
            // In its own transaction so the failure record survives this method's own rollback.
            selfProvider.getObject().recordFailedReply(reply);
            throw new ServiceException("Could not send the reply email. Please try again.");
        }
    }

    /**
     * Persists a failed-reply audit row outside of the caller's transaction, so it survives
     * even though {@link #sendReply} rolls back after re-throwing.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailedReply(HolidaysContactUsReply reply) {
        replyMapper.insert(reply);
    }

    @Override
    public List<HolidaysContactUsReplyVo> listReplies(Long id) {
        if (id == null) {
            throw new ServiceException("Contact us record id is required");
        }
        return replyMapper.selectVoList(Wrappers.lambdaQuery(HolidaysContactUsReply.class)
            .eq(HolidaysContactUsReply::getContactUsId, id)
            .orderByAsc(HolidaysContactUsReply::getId));
    }

    private String buildReplyHtml(String replyBody, CustomerContactUs original) {
        StringBuilder html = new StringBuilder();
        html.append("<p>").append(replyBody.replace("\n", "<br>")).append("</p>");
        html.append("<p>Best regards,<br>BoxHillTravel Team</p>");
        html.append("<hr><p style=\"color:#888\">On ").append(original.getCreateTime())
            .append(", ").append(StringUtils.blankToDefault(original.getFullName(), "you")).append(" wrote:</p>");
        html.append("<blockquote style=\"color:#888;border-left:2px solid #ccc;padding-left:10px\">")
            .append(StringUtils.blankToDefault(original.getMessage(), "").replace("\n", "<br>"))
            .append("</blockquote>");
        return html.toString();
    }

    private Wrapper<CustomerContactUs> buildQueryWrapper(CustomerContactUsBo bo) {
        CustomerContactUsBo query = bo == null ? new CustomerContactUsBo() : bo;
        return QueryBuilder.lambda(CustomerContactUs.class)
            .likeIfText(CustomerContactUs::getFullName, query.getFullName())
            .likeIfText(CustomerContactUs::getEmailAddress, query.getEmailAddress())
            .likeIfText(CustomerContactUs::getPhoneNumber, query.getPhoneNumber())
            .likeIfText(CustomerContactUs::getEnquiryType, query.getEnquiryType())
            .likeIfText(CustomerContactUs::getMessage, query.getMessage())
            .likeIfText(CustomerContactUs::getIpAddress, query.getIpAddress())
            .eqIfPresent(CustomerContactUs::getReadStatus, query.getReadStatus())
            .eqIfPresent(CustomerContactUs::getHandleStatus, query.getHandleStatus())
            .eqIfPresent(CustomerContactUs::getAssigneeId, query.getAssigneeId())
            .eqIfPresent(CustomerContactUs::getPreferredContactMethod, query.getPreferredContactMethod())
            .eq(CustomerContactUs::getDeleted, NOT_DELETED)
            .betweenParams(CustomerContactUs::getCreateTime, query.getParams(), "beginTime", "endTime")
            .orderByDesc(CustomerContactUs::getCreateTime)
            .orderByDesc(CustomerContactUs::getId)
            .build();
    }

    private int normalizeReadStatus(Integer readStatus) {
        if (readStatus == null) {
            return READ_STATUS_READ;
        }
        if (!Integer.valueOf(READ_STATUS_UNREAD).equals(readStatus) && !Integer.valueOf(READ_STATUS_READ).equals(readStatus)) {
            throw new ServiceException("Invalid contact us read status");
        }
        return readStatus;
    }
}
