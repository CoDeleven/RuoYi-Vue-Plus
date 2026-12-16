package com.boxhilltravel.core.utils;

import org.dromara.common.core.utils.StringUtils;

/**
 * Cross-checks preferredContactMethod against the other contact fields (#78), mirroring the
 * website's app/utils/contactPreference.ts: PHONE needs a phone; WHATSAPP/WECHAT need a matching
 * messagingApp; OTHER_APP needs any messagingApp; EMAIL needs an email.
 */
public final class ContactPreferenceValidator {

    private ContactPreferenceValidator() {
    }

    public static boolean isSatisfied(String preferredContactMethod, String email, String phone, String messagingApp) {
        if (StringUtils.isBlank(preferredContactMethod)) {
            return true;
        }
        return switch (preferredContactMethod) {
            case "EMAIL" -> StringUtils.isNotBlank(email);
            case "PHONE" -> StringUtils.isNotBlank(phone);
            case "WHATSAPP" -> "WHATSAPP".equals(messagingApp);
            case "WECHAT" -> "WECHAT".equals(messagingApp);
            case "OTHER_APP" -> StringUtils.isNotBlank(messagingApp);
            default -> true;
        };
    }

}
