package io.github.natank25.backend.api.config;

/** Paths shared outside the controllers. Each controller declares its own routes next to its handlers. */
public final class ApiRoutes {

    /** Prefix of every route of version 1 of the API. */
    public static final String V1 = "/api/v1";

    public static final String OIDC = V1 + "/auth/oidc";

    /** {@link #OIDC_CALLBACK} relative to {@link #OIDC}, for the controller that documents it. */
    public static final String OIDC_CALLBACK_PATH = "/{provider}/callback";

    /**
     * OIDC redirect URI: the provider sends the browser back here and Spring Security's login filter handles it.
     * Provider consoles must register this exact path.
     */
    public static final String OIDC_CALLBACK = OIDC + OIDC_CALLBACK_PATH;

    /** {@link #OIDC_CALLBACK} as the path pattern Spring Security's redirection endpoint matches. */
    public static final String OIDC_CALLBACK_PATTERN = OIDC_CALLBACK.replace("{provider}", "*");

    /** {@link #OIDC_CALLBACK} as the redirect URI template of a Spring Security client registration. */
    public static final String OIDC_CALLBACK_REDIRECT_URI_TEMPLATE =
            "{baseUrl}" + OIDC_CALLBACK.replace("{provider}", "{registrationId}");

    /** OAuth callback of a connected service. Provider consoles must register this exact path. */
    public static final String CONNECTION_CALLBACK = V1 + "/connections/{service}/callback";

    private ApiRoutes() {}
}
