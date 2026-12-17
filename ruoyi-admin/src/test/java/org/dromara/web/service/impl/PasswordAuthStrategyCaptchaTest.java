package org.dromara.web.service.impl;

import org.dromara.common.core.enums.DeviceType;
import org.dromara.common.core.enums.UserType;
import org.dromara.system.domain.vo.SysClientVo;
import org.dromara.web.service.IAuthStrategy;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** #209: the fix skips the image captcha for every non-PC client (customer website/app/wechat),
 * since the customer website never sends a captcha code/uuid and has its own protections
 * (Turnstile/rate limiting/honeypot). {@code PasswordAuthStrategy.login()} decides this with
 * {@code IAuthStrategy.expectedUserType(client) == UserType.APP_USER}, the same helper already
 * used for account-type checks elsewhere in this file - exercised directly here because the rest
 * of {@code login()} needs a live Spring context (ValidatorUtils/RedisUtils) this test module
 * doesn't have. */
@Tag("dev")
class PasswordAuthStrategyCaptchaTest {

    private SysClientVo clientOf(String deviceType) {
        SysClientVo client = new SysClientVo();
        client.setDeviceType(deviceType);
        return client;
    }

    @Test
    void pcClientIsASystemUserAndStillRequiresTheCaptcha() {
        assertEquals(UserType.SYS_USER, IAuthStrategy.expectedUserType(clientOf(DeviceType.PC.getDevice())));
    }

    @Test
    void appClientIsAnAppUserAndSkipsTheCaptcha() {
        assertEquals(UserType.APP_USER, IAuthStrategy.expectedUserType(clientOf(DeviceType.APP.getDevice())));
    }

    @Test
    void xcxClientIsAnAppUserAndSkipsTheCaptcha() {
        assertEquals(UserType.APP_USER, IAuthStrategy.expectedUserType(clientOf(DeviceType.XCX.getDevice())));
    }

    @Test
    void socialClientIsAnAppUserAndSkipsTheCaptcha() {
        assertEquals(UserType.APP_USER, IAuthStrategy.expectedUserType(clientOf(DeviceType.SOCIAL.getDevice())));
    }
}
