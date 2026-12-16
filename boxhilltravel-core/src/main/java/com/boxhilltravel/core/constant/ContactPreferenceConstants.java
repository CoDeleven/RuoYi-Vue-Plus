package com.boxhilltravel.core.constant;

import java.util.Set;

/**
 * Shared messaging-app / preferred-contact-method values, used by the account profile, checkout
 * and contact-us forms alike (#78).
 */
public interface ContactPreferenceConstants {

    Set<String> MESSAGING_APPS = Set.of("WHATSAPP", "WECHAT", "TELEGRAM", "LINE", "VIBER", "OTHER");

    Set<String> PREFERRED_CONTACT_METHODS = Set.of("EMAIL", "PHONE", "WHATSAPP", "WECHAT", "OTHER_APP");

    Set<String> BEST_CONTACT_TIMES = Set.of("ANY", "MORNING", "AFTERNOON", "EVENING");

    String DEFAULT_PREFERRED_CONTACT_METHOD = "EMAIL";

}
