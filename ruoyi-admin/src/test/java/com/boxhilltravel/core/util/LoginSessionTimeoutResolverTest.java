package com.boxhilltravel.core.util;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalLong;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Login session length (#124 "keep me signed in", #153 content-only AI account): both long
 * sessions are decided from facts the server already verified, never from client input alone.
 */
@Tag("dev")
@Tag("prod")
class LoginSessionTimeoutResolverTest {

    private static final long REMEMBER_ME_SECONDS = 2_592_000L;
    private static final String CONTENT_AI_ROLE = "content-ai";
    private static final long CONTENT_AI_SECONDS = 15_552_000L;

    @Test
    void customerRememberMeAppliesOnlyWhenRequestedAndAccountIsCustomer() {
        OptionalLong result = LoginSessionTimeoutResolver.resolve(true, true, REMEMBER_ME_SECONDS,
            Set.of(), CONTENT_AI_ROLE, CONTENT_AI_SECONDS);
        assertTrue(result.isPresent());
        assertEquals(REMEMBER_ME_SECONDS, result.getAsLong());
    }

    @Test
    void rememberMeRequestedOnAStaffAccountIsIgnored() {
        // A staff/admin login can never widen its own session by sending rememberMe=true --
        // only a verified customer (app_user) account qualifies.
        OptionalLong result = LoginSessionTimeoutResolver.resolve(true, false, REMEMBER_ME_SECONDS,
            Set.of(), CONTENT_AI_ROLE, CONTENT_AI_SECONDS);
        assertTrue(result.isEmpty());
    }

    @Test
    void contentAiRoleGetsTheLongSessionRegardlessOfRememberMe() {
        OptionalLong result = LoginSessionTimeoutResolver.resolve(false, false, REMEMBER_ME_SECONDS,
            Set.of("content-ai"), CONTENT_AI_ROLE, CONTENT_AI_SECONDS);
        assertTrue(result.isPresent());
        assertEquals(CONTENT_AI_SECONDS, result.getAsLong());
    }

    @Test
    void ordinaryStaffRoleGetsNoOverride() {
        OptionalLong result = LoginSessionTimeoutResolver.resolve(false, false, REMEMBER_ME_SECONDS,
            Set.of("admin", "editor"), CONTENT_AI_ROLE, CONTENT_AI_SECONDS);
        assertTrue(result.isEmpty());
    }

    @Test
    void nullRolePermissionsIsTreatedAsNoRoles() {
        OptionalLong result = LoginSessionTimeoutResolver.resolve(false, false, REMEMBER_ME_SECONDS,
            null, CONTENT_AI_ROLE, CONTENT_AI_SECONDS);
        assertTrue(result.isEmpty());
    }

    @Test
    void contentAiRoleKeyIsCaseSensitiveAndExact() {
        // Guards against a role key like "Content-AI" or "content-ai-readonly" accidentally matching.
        OptionalLong result = LoginSessionTimeoutResolver.resolve(false, false, REMEMBER_ME_SECONDS,
            List.of("Content-AI", "content-ai-readonly"), CONTENT_AI_ROLE, CONTENT_AI_SECONDS);
        assertTrue(result.isEmpty());
    }

}
