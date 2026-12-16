package com.boxhilltravel.core.util;

import java.util.Collection;
import java.util.OptionalLong;

/**
 * Decides whether a password login gets a non-default session length, based only on facts the
 * server already verified (the account's own type and role membership) -- never on anything the
 * client sent in the request body. See {@code PasswordAuthStrategy} for the two cases this
 * covers: "keep me signed in" (customer accounts, #124) and the content-only AI service account
 * (#153).
 */
public final class LoginSessionTimeoutResolver {

    private LoginSessionTimeoutResolver() {
    }

    /**
     * @param rememberMeRequested  the client asked to stay signed in
     * @param isCustomerAccount    the authenticated account is a customer (app_user), not staff
     * @param rememberMeTimeoutSeconds session length to use for a customer "keep me signed in" login
     * @param rolePermissions      the authenticated account's own role keys, as already loaded from the database
     * @param contentAiRoleKey     the role key that marks the content-only AI service account
     * @param contentAiTimeoutSeconds session length to use for that account
     * @return the timeout to apply, or empty to leave the client's own configured timeout in place
     */
    public static OptionalLong resolve(boolean rememberMeRequested, boolean isCustomerAccount, long rememberMeTimeoutSeconds,
                                        Collection<String> rolePermissions, String contentAiRoleKey, long contentAiTimeoutSeconds) {
        if (rememberMeRequested && isCustomerAccount) {
            return OptionalLong.of(rememberMeTimeoutSeconds);
        }
        if (rolePermissions != null && rolePermissions.contains(contentAiRoleKey)) {
            return OptionalLong.of(contentAiTimeoutSeconds);
        }
        return OptionalLong.empty();
    }

}
