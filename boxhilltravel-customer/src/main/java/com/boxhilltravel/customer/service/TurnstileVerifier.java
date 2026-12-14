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
 * <p>
 * {@code turnstile.required} (env TURNSTILE_REQUIRED) decides what happens when the check cannot run:
 * <ul>
 *     <li>required = true (prod default): fail closed. A missing secret key or a missing/invalid token rejects the form.</li>
 *     <li>required = false (dev/local): while TURNSTILE_SECRET_KEY is empty the check is skipped, so local forms work
 *     without keys. Once a secret key is set, tokens are always verified.</li>
 * </ul>
 * A passed check must also come from our own website (TURNSTILE_ALLOWED_HOSTNAMES, subdomains included).
 */
@Slf4j
@Service
public class TurnstileVerifier {

    private static final String SITEVERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
    private static final int TIMEOUT_MS = 5000;

    private final String secretKey;
    private final List<String> allowedHostnames;
    private final boolean required;

    public TurnstileVerifier(
        @Value("${turnstile.secret-key:${TURNSTILE_SECRET_KEY:}}") String secretKey,
        @Value("${turnstile.allowed-hostnames:${TURNSTILE_ALLOWED_HOSTNAMES:boxhilltravel.com}}") String allowedHostnames,
        @Value("${turnstile.required:${TURNSTILE_REQUIRED:false}}") boolean required) {
        this.secretKey = StringUtils.trim(secretKey);
        this.required = required;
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
        } else if (required) {
            log.warn("Turnstile is REQUIRED but TURNSTILE_SECRET_KEY is not set: every contact/quote form submission "
                + "will be rejected. Set TURNSTILE_SECRET_KEY (and NUXT_PUBLIC_TURNSTILE_SITE_KEY on the website), "
                + "or set TURNSTILE_REQUIRED=false");
        } else {
            log.warn("Turnstile check is OFF: TURNSTILE_SECRET_KEY is not set and TURNSTILE_REQUIRED=false, "
                + "so the website forms accept submissions without it");
        }
    }

    public boolean isRequired() {
        return required;
    }

    public boolean isEnabled() {
        return StringUtils.isNotBlank(secretKey);
    }

    /**
     * @return true when the token is valid, or when Turnstile is neither configured nor required
     */
    public boolean verify(String token, String remoteIp) {
        if (!isEnabled()) {
            if (required) {
                log.warn("Turnstile is required but not configured (TURNSTILE_SECRET_KEY is empty): rejecting form submission");
                return false;
            }
            return true;
        }
        if (StringUtils.isBlank(token)) {
            return false;
        }
        return callSiteverify(token, remoteIp);
    }

    /**
     * Calls Cloudflare siteverify; package-private and separate so tests can stub the network call.
     */
    boolean callSiteverify(String token, String remoteIp) {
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
