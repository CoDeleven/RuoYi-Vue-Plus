package com.boxhilltravel.manager.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.boxhilltravel.core.domain.bo.StripeWebhookEventBo;
import com.boxhilltravel.core.domain.vo.StripeWebhookEventVo;
import com.boxhilltravel.payment.service.StripeWebhookService;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.domain.R;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.redis.annotation.RepeatSubmit;
import org.dromara.common.web.core.BaseController;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Stripe webhook inbox for staff (#238 B8): lists events the automatic recovery scan could not
 * process, including ones it has given up on (DEAD), and lets staff retry one by hand.
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/boxhilltravel_manager/stripe_webhook")
public class StripeWebhookAdminController extends BaseController {

    private final StripeWebhookService stripeWebhookService;

    @SaCheckPermission("boxhilltravel_manager:stripe_webhook:list")
    @GetMapping("/list")
    public R<PageResult<StripeWebhookEventVo>> list(StripeWebhookEventBo bo, PageQuery pageQuery) {
        return R.ok(stripeWebhookService.queryPageList(bo, pageQuery));
    }

    @SaCheckPermission("boxhilltravel_manager:stripe_webhook:retry")
    @RepeatSubmit(interval = 5000, message = "This event is already being retried. Please wait a moment.")
    @PostMapping("/{id}/retry")
    public R<Void> retry(@NotNull(message = "Event id is required") @PathVariable Long id) {
        stripeWebhookService.retry(id);
        return R.ok();
    }

}
