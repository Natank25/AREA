package io.github.natank25.backend.api.connections;

/**
 * A service authorization that failed after its state was recognised, so the user can be sent back to the client
 * that started it with an {@code error} code instead of seeing an error page.
 */
public class ConnectionAuthorizationFailure extends RuntimeException {

    /** The user refused, or the provider reported an error. */
    public static final String ACCESS_DENIED = "access_denied";
    /** The authorization expired, belongs to another service, or the provider sent no code. */
    public static final String INVALID_REQUEST = "invalid_request";
    /** The account no longer exists or is disabled. */
    public static final String ACCOUNT_UNAVAILABLE = "account_unavailable";
    /** The service is disabled or its OAuth configuration was removed. */
    public static final String SERVICE_UNAVAILABLE = "service_unavailable";
    /** The provider's token exchange failed or returned an unusable response. */
    public static final String PROVIDER_ERROR = "provider_error";

    private final String clientRedirectUri;
    private final String error;

    public ConnectionAuthorizationFailure(String clientRedirectUri, String error) {
        super("Service authorization failed: " + error);
        this.clientRedirectUri = clientRedirectUri;
        this.error = error;
    }

    public String clientRedirectUri() {
        return clientRedirectUri;
    }

    public String error() {
        return error;
    }
}
