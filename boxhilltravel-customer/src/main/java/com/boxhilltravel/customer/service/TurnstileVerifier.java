package com.boxhilltravel.customer.service;

import cn.hutool.http.HttpRequest;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.common.json.utils.JsonUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Cloudflare Turnstile check for the public forms (contact us, free quote).
 * Switched off while TURNSTILE_SECRET_KEY is empty, so the forms keep working until keys are set up.
 * A passed check must also come from our own website (TURNSTILE_ALLOWED_HOSTNAMES, subdomains included).
 */
@Slf4j
@Service
public class TurnstileVerifier {

    private static final String SITEVERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
    private static final int TIMEOUT_MS = 5000;

    private final String secretKey;
    private final List<String> allowedHostnames;

    public TurnstileVerifier(
        @Value("${turnstile.secret-key:${TURNSTILE_SECRET_KEY:}}") String secretKey,
        @Value("${turnstile.allowed-hostnames:${TURNSTILE_ALLOWED_HOSTNAMES:boxhilltravel.com}}") String allowedHostnames) {
        this.secretKey = StringUtils.trim(secretKey);
        this.allowedHostnames = Arrays.stream(StringUtils.trimToEmpty(allowedHostnames).split(","))
            .map(host -> host.trim().toLowerCase(Locale.ROOT))
            .filter(StringUtils::isNotBlank)
            .toList();
    }

    @PostConstruct
    void logStatus() {
        if (isEnabled()) {
            log.info("Turnstile check is on for the website forms (allowed hostnames: {})",
                allowedHostnames.isEmpty() ? "any" : allowedHostnames);
        } else {
            log.warn("Turnstile check is OFF: TURNSTILE_SECRET_KEY is not set, so the website forms accept submissions without it");
        }
    }

    public boolean isEnabled() {
        return StringUtils.isNotBlank(secretKey);
    }

    /**
     * @return true when the token is valid, or when Turnstile is not configured
     */
    public boolean verify(String token, String remoteIp) {
        if (!isEnabled()) {
            return true;
        }
        if (StringUtils.isBlank(token)) {
            return false;
        }
        Map<String, Object> form = new HashMap<>();
        form.put("secret", secretKey);
        form.put("response", token);
        if (StringUtils.isNotBlank(remoteIp)) {
            form.put("remoteip", remoteIp);
        }
        try {
            String body = HttpRequest.post(SITEVERIFY_URL).form(form).timeout(TIMEOUT_MS).execute().body();
            Map<String, Object> result = JsonUtils.parseMap(body);
            if (result == null || !Boolean.TRUE.equals(result.get("success"))) {
                log.warn("Turnstile check failed, error codes: {}", result == null ? body : result.get("error-codes"));
                return false;
            }
            String hostname = result.get("hostname") == null ? "" : result.get("hostname").toString();
            if (!isAllowedHostname(hostname)) {
                log.warn("Turnstile token was issued for another website: '{}'", hostname);
                return false;
            }
            return true;
        } catch (Exception e) {
            log.warn("Turnstile verification request failed: {}", e.getMessage());
            return false;
        }
    }

    private boolean isAllowedHostname(String hostname) {
        if (allowedHostnames.isEmpty()) {
            return true;
        }
        String host = hostname.toLowerCase(Locale.ROOT);
        return allowedHostnames.stream().anyMatch(allowed -> host.equals(allowed) || host.endsWith("." + allowed));
    }
}
