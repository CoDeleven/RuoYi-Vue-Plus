package com.boxhilltravel.customer.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.boxhilltravel.customer.domain.bo.ConfirmPasswordResetBo;
import com.boxhilltravel.customer.domain.bo.RequestPasswordResetBo;
import com.boxhilltravel.customer.service.ICustomerPasswordResetService;
import com.boxhilltravel.customer.service.TurnstileVerifier;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.R;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.ServletUtils;
import org.dromara.common.redis.annotation.RepeatSubmit;
import org.dromara.common.web.core.BaseController;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * "Forgot password" API: request a reset link by email, then set a new password with it (#124).
 */
@SaIgnore
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/auth/password-reset")
public class CustomerPasswordResetApi extends BaseController {

    private static final int FORBIDDEN = 403;

    private final ICustomerPasswordResetService passwordResetService;
    private final TurnstileVerifier turnstileVerifier;

    @RepeatSubmit(message = "A reset email was already sent. Please wait a moment before trying again.")
    @PostMapping("/request")
    public R<Void> request(@Valid @RequestBody RequestPasswordResetBo bo) {
        String clientIp = ServletUtils.getClientIP();
        if (!turnstileVerifier.verify(bo.getTurnstileToken(), clientIp)) {
            throw new ServiceException("Verification failed. Please try again.", FORBIDDEN);
        }
        passwordResetService.requestReset(bo);
        return R.ok();
    }

    @RepeatSubmit
    @PostMapping("/confirm")
    public R<Void> confirm(@Valid @RequestBody ConfirmPasswordResetBo bo) {
        passwordResetService.confirmReset(bo);
        return R.ok();
    }
}
