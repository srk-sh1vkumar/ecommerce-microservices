package com.ecommerce.common.security;

/**
 * Rules for {@code @PreAuthorize} on endpoints that handle one customer's data.
 * The logged-in user's name is the email in their token.
 */
public final class AccessRules {

    public static final String STAFF = "hasAnyRole('ADMIN', 'MANAGER')";

    /** For methods with a {@code userEmail} parameter. */
    public static final String OWNER_OR_STAFF =
            STAFF + " or authentication.name.equalsIgnoreCase(#userEmail)";

    /** For methods with a {@code request} body that has a {@code userEmail}. */
    public static final String REQUEST_OWNER_OR_STAFF =
            STAFF + " or authentication.name.equalsIgnoreCase(#request.userEmail)";

    private AccessRules() {
    }
}
