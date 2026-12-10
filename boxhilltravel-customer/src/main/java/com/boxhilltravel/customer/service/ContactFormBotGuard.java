package com.boxhilltravel.customer.service;

import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import org.dromara.common.core.utils.StringUtils;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

/**
 * Cheap bot traps for the public contact / free-quote form.
 * <p>
 * Both fields are optional, so older website builds that don't send them keep working:
 * <ul>
 *     <li>{@code website}: hidden honeypot input; people leave it empty, form-filling bots don't.</li>
 *     <li>{@code formStartedAt}: epoch ms when the page showed the form. A submission less than
 *     {@link #MIN_FILL_TIME} later, a time in the future, or one older than {@link #MAX_FORM_AGE} is treated as a bot.</li>
 * </ul>
 * Callers should drop a flagged submission silently (answer OK, save nothing) so bots get no signal.
 */
@Component
public class ContactFormBotGuard {

    static final Duration MIN_FILL_TIME = Duration.ofSeconds(3);
    static final Duration MAX_FORM_AGE = Duration.ofHours(24);

    private final Clock clock;

    public ContactFormBotGuard() {
        this(Clock.systemUTC());
    }

    ContactFormBotGuard(Clock clock) {
        this.clock = clock;
    }

    /**
     * @return why the submission looks automated, or null when it looks like a person
     */
    public String detectBot(CustomerContactUsBo bo) {
        if (bo == null) {
            return null;
        }
        if (StringUtils.isNotEmpty(bo.getWebsite())) {
            return "honeypot field filled";
        }
        Long startedAt = bo.getFormStartedAt();
        if (startedAt == null) {
            return null;
        }
        long elapsedMs = clock.millis() - startedAt;
        if (elapsedMs < 0) {
            return "form start time is in the future";
        }
        if (elapsedMs < MIN_FILL_TIME.toMillis()) {
            return "submitted " + elapsedMs + " ms after the form was shown";
        }
        if (elapsedMs > MAX_FORM_AGE.toMillis()) {
            return "form start time is older than 24 hours";
        }
        return null;
    }
}
