package com.boxhilltravel.customer.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.BCrypt;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.boxhilltravel.core.config.CustomerAuthProperties;
import com.boxhilltravel.core.config.NotifyProperties;
import com.boxhilltravel.core.domain.CustomerPasswordResetToken;
import com.boxhilltravel.core.mapper.CustomerPasswordResetTokenMapper;
import com.boxhilltravel.customer.domain.bo.ConfirmPasswordResetBo;
import com.boxhilltravel.customer.domain.bo.RequestPasswordResetBo;
import com.boxhilltravel.customer.service.ICustomerPasswordResetService;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.constant.SystemConstants;
import org.dromara.common.core.enums.UserType;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mail.config.properties.MailProperties;
import org.dromara.common.mail.core.MailBuilder;
import org.dromara.system.domain.SysUser;
import org.dromara.system.domain.vo.SysUserVo;
import org.dromara.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;

@RequiredArgsConstructor
@Service
public class CustomerPasswordResetServiceImpl implements ICustomerPasswordResetService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final SysUserMapper userMapper;
    private final CustomerPasswordResetTokenMapper tokenMapper;
    private final CustomerAuthProperties authProperties;
    private final NotifyProperties notifyProperties;
    private final MailProperties mailProperties;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void requestReset(RequestPasswordResetBo bo) {
        if (!mailProperties.getEnabled()) {
            throw new ServiceException("Email service is not available");
        }
        String email = normalizeEmail(bo.getEmail());
        SysUserVo user = userMapper.lambda()
            .eq(SysUser::getUserName, email)
            .eq(SysUser::getUserType, UserType.APP_USER.getUserType())
            .voOne();
        // Silently do nothing for an unknown address, so a stranger can't use this to find out
        // which emails are registered
        if (user == null || SystemConstants.DISABLE.equals(user.getStatus())) {
            return;
        }
        tokenMapper.delete(new LambdaQueryWrapper<CustomerPasswordResetToken>()
            .eq(CustomerPasswordResetToken::getUserId, user.getUserId())
            .isNull(CustomerPasswordResetToken::getUsedTime));
        String rawToken = generateToken();
        CustomerPasswordResetToken token = new CustomerPasswordResetToken();
        token.setUserId(user.getUserId());
        token.setTokenHash(hash(rawToken));
        token.setExpireTime(LocalDateTime.now().plusMinutes(authProperties.getPasswordResetTokenMinutes()));
        tokenMapper.insert(token);

        String link = notifyProperties.getSiteUrl() + "/reset-password?token=" + rawToken;
        MailBuilder.of().to(email).subject("Reset your BoxHillTravel password").html(
            "<p>We received a request to reset your BoxHillTravel password.</p>"
                + "<p><a href=\"" + link + "\">Reset your password</a></p>"
                + "<p>This link expires in " + authProperties.getPasswordResetTokenMinutes() + " minutes. "
                + "If you didn't request this, you can ignore this email.</p>"
        ).send();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmReset(ConfirmPasswordResetBo bo) {
        String tokenHash = hash(bo.getToken());
        CustomerPasswordResetToken token = tokenMapper.selectOne(new LambdaQueryWrapper<CustomerPasswordResetToken>()
            .eq(CustomerPasswordResetToken::getTokenHash, tokenHash));
        if (token == null || token.getUsedTime() != null || token.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new ServiceException("This reset link is invalid or has expired. Please request a new one.");
        }
        SysUserVo user = userMapper.selectVoById(token.getUserId());
        if (user == null) {
            throw new ServiceException("This reset link is invalid or has expired. Please request a new one.");
        }
        int rows = userMapper.lambda()
            .set(SysUser::getPassword, BCrypt.hashpw(bo.getNewPassword()))
            .set(SysUser::getPasswordConfigured, true)
            .eq(SysUser::getUserId, user.getUserId())
            .updateCount();
        if (rows != 1) throw new ServiceException("Failed to update password");
        token.setUsedTime(LocalDateTime.now());
        tokenMapper.updateById(token);
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        return DigestUtil.sha256Hex(token);
    }

    private String normalizeEmail(String value) {
        return StrUtil.trim(value).toLowerCase(Locale.ROOT);
    }
}
