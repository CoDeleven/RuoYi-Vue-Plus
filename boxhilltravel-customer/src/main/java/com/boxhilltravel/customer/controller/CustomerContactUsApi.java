package com.boxhilltravel.customer.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import com.boxhilltravel.customer.service.ICustomerContactUsService;
import com.boxhilltravel.customer.service.TurnstileVerifier;
import org.dromara.common.core.exception.ServiceException;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.R;
import org.dromara.common.core.validate.AddGroup;
import org.dromara.common.core.utils.ServletUtils;
import org.dromara.common.redis.annotation.RateLimiter;
import org.dromara.common.redis.annotation.RepeatSubmit;
import org.dromara.common.redis.enums.LimitType;
import org.dromara.common.web.core.BaseController;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customer contact us API.
 */
@SaIgnore
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/contact-us")
public class CustomerContactUsApi extends BaseController {

    private static final int FORBIDDEN = 403;

    private final ICustomerContactUsService contactUsService;
    private final TurnstileVerifier turnstileVerifier;

    @RepeatSubmit(message = "Your request was already sent. Please wait a moment before sending it again.")
    @RateLimiter(time = 600, count = 5, limitType = LimitType.IP)
    @PostMapping
    public R<Void> submit(@Validated(AddGroup.class) @RequestBody CustomerContactUsBo bo) {
        String clientIp = ServletUtils.getClientIP();
        if (!turnstileVerifier.verify(bo.getTurnstileToken(), clientIp)) {
            throw new ServiceException("Verification failed. Please try again.", FORBIDDEN);
        }
        return toAjax(contactUsService.submit(bo, clientIp));
    }
}
