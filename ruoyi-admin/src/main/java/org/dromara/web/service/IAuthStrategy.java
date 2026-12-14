package org.dromara.web.service;


import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.util.ObjectUtil;
import org.dromara.common.core.enums.DeviceType;
import org.dromara.common.core.enums.UserType;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.exception.user.UserException;
import org.dromara.common.core.utils.SpringUtils;
import org.dromara.common.satoken.utils.LoginHelper;
import org.dromara.system.domain.vo.SysClientVo;
import org.dromara.system.domain.vo.SysUserVo;
import org.dromara.web.domain.vo.LoginVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Consumer;

/**
 * 授权策略
 *
 * @author Michelle.Chung
 */
public interface IAuthStrategy {

    String BASE_NAME = "AuthStrategy";

    /**
     * 登录
     *
     * @param body      登录对象
     * @param client    授权管理视图对象
     * @param grantType 授权类型
     * @return 登录验证信息
     */
    static LoginVo login(String body, SysClientVo client, String grantType) {
        // 授权类型和客户端id
        String beanName = grantType + BASE_NAME;
        if (!SpringUtils.containsBean(beanName)) {
            throw new ServiceException("授权类型不正确!");
        }
        IAuthStrategy instance = SpringUtils.getBean(beanName);
        return instance.login(body, client);
    }

    /**
     * 按客户端配置构建统一登录参数。
     *
     * @param client 客户端配置
     * @return Sa-Token 登录参数
     */
    static SaLoginParameter buildLoginParameter(SysClientVo client) {
        return buildLoginParameter(client, null);
    }

    /**
     * 按客户端配置构建统一登录参数，并预留自定义扩展入口。
     *
     * @param client     客户端配置
     * @param customizer 自定义扩展逻辑
     * @return Sa-Token 登录参数
     */
    static SaLoginParameter buildLoginParameter(SysClientVo client, Consumer<SaLoginParameter> customizer) {
        SaLoginParameter model = new SaLoginParameter();
        model.setDeviceType(client.getDeviceType());
        model.setTimeout(client.getTimeout());
        model.setActiveTimeout(client.getActiveTimeout());
        model.setExtra(LoginHelper.CLIENT_KEY, client.getClientId());
        model.setExtra(LoginHelper.CLIENT_ACCESS_PATH_KEY, client.getAccessPath());
        model.setExtra(LoginHelper.CLIENT_IP_WHITELIST_KEY, client.getIpWhitelist());
        if (ObjectUtil.isNotNull(customizer)) {
            customizer.accept(model);
        }
        return model;
    }

    /**
     * 登录
     *
     * @param body   登录对象
     * @param client 授权管理视图对象
     * @return 当前策略完成认证后的登录结果
     */
    LoginVo login(String body, SysClientVo client);

    Logger USER_TYPE_LOG = LoggerFactory.getLogger(IAuthStrategy.class);

    /**
     * 根据客户端设备类型判断该客户端期望的账号类型：pc 端（后台管理）只接受系统用户，
     * 其余设备类型（app/小程序/社交登录等面向顾客的客户端）只接受网站客户账号。
     *
     * @param client 当前客户端配置
     * @return 该客户端允许登录的账号类型
     */
    static UserType expectedUserType(SysClientVo client) {
        return DeviceType.PC.getDevice().equals(client.getDeviceType()) ? UserType.SYS_USER : UserType.APP_USER;
    }

    /**
     * 校验账号类型是否与当前客户端匹配，每种登录方式（密码/邮箱/短信/第三方等）都必须调用。
     * <p>
     * 账号类型校验很重要：网站客户账号（app_user）不能用后台客户端（pc）登录，反之亦然——否则
     * 顾客拿着自己的登录凭证就能换到一个后台 token，访问到没有权限校验的后台接口。不匹配时按
     * "账号不存在"处理，避免暴露账号真实存在但类型不对。
     *
     * @param user       已按用户名/邮箱/手机号等加载到的用户
     * @param client     当前客户端配置
     * @param identifier 用于异常信息和日志的标识（用户名/邮箱/手机号等）
     */
    static void checkUserType(SysUserVo user, SysClientVo client, String identifier) {
        if (!expectedUserType(client).getUserType().equals(user.getUserType())) {
            USER_TYPE_LOG.info("登录用户：{} 的账号类型（{}）与客户端（{}）不匹配.", identifier, user.getUserType(), client.getClientKey());
            throw new UserException("user.not.exists", identifier);
        }
    }

}
