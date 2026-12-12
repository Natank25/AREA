package io.github.natank25.backend.api.config;

public final class ApiRoutes {

    public static final String PING = "/api/v1/ping";
    public static final String HEALTH = "/api/v1/health";
    public static final String CATALOG = "/api/v1/catalog";
    public static final String OIDC_PROVIDERS = "/api/v1/oidc/providers";
    public static final String OPENAPI = "/api/v1/openapi";
    public static final String AUTH_REGISTER = "/api/v1/auth/register";
    public static final String AUTH_LOGIN = "/api/v1/auth/login";
    public static final String AUTH_LOGOUT = "/api/v1/auth/logout";
    public static final String ME = "/api/v1/me";
    public static final String CONNECTIONS = "/api/v1/connections";
    public static final String CONNECTION_AUTHORIZE = "/api/v1/connections/{service}/authorize";
    public static final String CONNECTION_CALLBACK = "/api/v1/connections/{service}/callback";
    public static final String CONNECTION_EXCHANGE = "/api/v1/connections/{service}/exchange";
    public static final String CONNECTION = "/api/v1/connections/{service}";
    public static final String WORKFLOWS = "/api/v1/workflows";
    public static final String WORKFLOW = "/api/v1/workflows/{workflowId}";
    public static final String WORKFLOW_ENABLE = "/api/v1/workflows/{workflowId}/enable";
    public static final String WORKFLOW_DISABLE = "/api/v1/workflows/{workflowId}/disable";
    public static final String WORKFLOW_VALIDATE = "/api/v1/workflows/validate";
    public static final String WORKFLOW_RUN = "/api/v1/workflows/{workflowId}/run";
    public static final String WORKFLOW_EXECUTIONS = "/api/v1/workflows/{workflowId}/executions";
    public static final String EXECUTION = "/api/v1/executions/{executionId}";
    public static final String ADMIN_USERS = "/api/v1/admin/users";
    public static final String ADMIN_USER = "/api/v1/admin/users/{userId}";
    public static final String ADMIN_SERVICES = "/api/v1/admin/services";
    public static final String ADMIN_SERVICE = "/api/v1/admin/services/{serviceId}";
    public static final String ADMIN_AUDIT_EVENTS = "/api/v1/admin/audit-events";
    public static final String OIDC_LOGIN = "/api/v1/auth/oidc/{provider}/login";
    /**
     * OIDC redirect URI: the provider sends the browser back here and Spring Security's login filter handles it.
     * Provider consoles must register this exact path.
     */
    public static final String OIDC_CALLBACK = "/api/v1/auth/oidc/{provider}/callback";
    /** {@link #OIDC_CALLBACK} as the path pattern Spring Security's redirection endpoint matches. */
    public static final String OIDC_CALLBACK_PATTERN = OIDC_CALLBACK.replace("{provider}", "*");
    /** {@link #OIDC_CALLBACK} as the redirect URI template of a Spring Security client registration. */
    public static final String OIDC_CALLBACK_REDIRECT_URI_TEMPLATE =
            "{baseUrl}" + OIDC_CALLBACK.replace("{provider}", "{registrationId}");

    public static final String OIDC_EXCHANGE = "/api/v1/auth/oidc/exchange";

    private ApiRoutes() {}
}
