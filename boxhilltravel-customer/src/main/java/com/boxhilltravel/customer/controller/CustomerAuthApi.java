package com.boxhilltravel.customer.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.boxhilltravel.customer.domain.bo.CustomerSocialLoginBo;
import com.boxhilltravel.customer.domain.vo.CustomerLoginVo;
import com.boxhilltravel.customer.service.ICustomerAuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.R;
import org.dromara.common.redis.annotation.RateLimiter;
import org.dromara.common.redis.enums.LimitType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Customer authentication API.
 */
@SaIgnore
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/auth")
public class CustomerAuthApi {

    private final ICustomerAuthService customerAuthService;

    @GetMapping("/social/binding/{source}")
    public R<String> socialBinding(@PathVariable String source) {
        return R.data(customerAuthService.socialBindingUrl(source));
    }

    // This is the only anonymous login/registration entrypoint for customer accounts in this
    // codebase (there is no separate username/password register or login API) - rate limit it
    // per IP so it can't be used to hammer the social provider or spam-create accounts.
    @RateLimiter(time = 600, count = 10, limitType = LimitType.IP)
    @PostMapping("/social/login")
    public R<CustomerLoginVo> socialLogin(@Valid @RequestBody CustomerSocialLoginBo bo) {
        return R.ok(customerAuthService.socialLogin(bo));
    }

}
