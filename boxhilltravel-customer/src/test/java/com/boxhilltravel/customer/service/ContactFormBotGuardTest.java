package com.boxhilltravel.customer.service;

import com.boxhilltravel.core.domain.bo.CustomerContactUsBo;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@Tag("dev")
@Tag("prod")
@Tag("local")
class ContactFormBotGuardTest {

    private static final Instant NOW = Instant.parse("2026-12-06T10:00:00Z");
    private final ContactFormBotGuard guard = new ContactFormBotGuard(Clock.fixed(NOW, ZoneOffset.UTC));

    private static CustomerContactUsBo form(String website, Long startedAt) {
        CustomerContactUsBo bo = new CustomerContactUsBo();
        bo.setFullName("Jane Doe");
        bo.setEmailAddress("jane@example.com");
        bo.setMessage("Hello");
        bo.setWebsite(website);
        bo.setFormStartedAt(startedAt);
        return bo;
    }

    private static long ago(Duration d) {
        return NOW.minus(d).toEpochMilli();
    }

    @Test
    void olderClientsWithoutTrapFieldsAreAccepted() {
        assertNull(guard.detectBot(form(null, null)));
        assertNull(guard.detectBot(form("", null)));
    }

    @Test
    void filledHoneypotIsBot() {
        assertNotNull(guard.detectBot(form("http://spam.example", null)));
        assertNotNull(guard.detectBot(form(" ", ago(Duration.ofMinutes(2)))));
    }

    @Test
    void normalFillTimeIsAccepted() {
        assertNull(guard.detectBot(form(null, ago(Duration.ofSeconds(3)))));
        assertNull(guard.detectBot(form(null, ago(Duration.ofMinutes(5)))));
        assertNull(guard.detectBot(form(null, ago(Duration.ofHours(24)))));
    }

    @Test
    void tooFastIsBot() {
        assertNotNull(guard.detectBot(form(null, ago(Duration.ofMillis(2999)))));
        assertNotNull(guard.detectBot(form(null, NOW.toEpochMilli())));
    }

    @Test
    void futureOrStaleStartTimeIsBot() {
        assertNotNull(guard.detectBot(form(null, NOW.plusSeconds(60).toEpochMilli())));
        assertNotNull(guard.detectBot(form(null, ago(Duration.ofHours(24).plusMillis(1)))));
        assertNotNull(guard.detectBot(form(null, 0L)));
    }
}
