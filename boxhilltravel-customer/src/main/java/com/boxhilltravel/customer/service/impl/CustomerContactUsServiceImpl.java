package com.boxhilltravel.customer.service.impl;

import com.boxhilltravel.core.domain.CustomerContactUs;
import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import com.boxhilltravel.core.mapper.CustomerContactUsMapper;
import com.boxhilltravel.customer.service.ICustomerContactUsService;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.MapstructUtils;
import org.dromara.common.core.utils.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Customer contact us service implementation.
 */
@RequiredArgsConstructor
@Service
public class CustomerContactUsServiceImpl implements ICustomerContactUsService {

    private static final int READ_STATUS_UNREAD = 0;

    // Keep in sync with the website's useFormBotCheck composable (app/composables/useFormBotCheck.ts)
    private static final long MIN_SUBMIT_MILLIS = 3000L;

    private final CustomerContactUsMapper contactUsMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean submit(CustomerContactUsBo bo, String ipAddress) {
        if (looksLikeBot(bo)) {
            // Pretend it worked so a bot can't learn it was caught: don't persist the row and
            // don't send any "new enquiry" notification.
            return true;
        }
        CustomerContactUs add = MapstructUtils.convert(bo, CustomerContactUs.class);
        if (add == null) {
            throw new ServiceException("Contact us request is required");
        }
        normalize(add);
        add.setIpAddress(StringUtils.trim(ipAddress));
        add.setReadStatus(READ_STATUS_UNREAD);
        add.setReadTime(null);
        LocalDateTime now = LocalDateTime.now();
        add.setCreateTime(now);
        add.setUpdateTime(now);
        return contactUsMapper.insert(add) > 0;
    }

    // Honeypot filled in, or the form was submitted suspiciously fast after it rendered
    private boolean looksLikeBot(CustomerContactUsBo bo) {
        if (StringUtils.isNotBlank(bo.getWebsite())) {
            return true;
        }
        Long startedAt = bo.getFormStartedAt();
        return startedAt != null && System.currentTimeMillis() - startedAt < MIN_SUBMIT_MILLIS;
    }

    // email_address, phone_number and enquiry_type are NOT NULL columns, but only one contact
    // channel is required, so a missing value is stored as an empty string
    private void normalize(CustomerContactUs add) {
        add.setFullName(StringUtils.trim(add.getFullName()));
        add.setEmailAddress(StringUtils.blankToDefault(StringUtils.trim(add.getEmailAddress()), ""));
        add.setPhoneNumber(StringUtils.blankToDefault(StringUtils.trim(add.getPhoneNumber()), ""));
        add.setEnquiryType(StringUtils.blankToDefault(StringUtils.trim(add.getEnquiryType()), ""));
        add.setMessage(StringUtils.trim(add.getMessage()));
    }
}
