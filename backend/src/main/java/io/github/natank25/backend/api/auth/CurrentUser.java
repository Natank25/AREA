package io.github.natank25.backend.api.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Resolves a {@link io.github.natank25.backend.auth.User} parameter to the account that owns the request's active
 * {@code Authorization: Bearer} session. The request is rejected with 401 when the token is missing, malformed,
 * expired or revoked, and with 403 when the account is disabled.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface CurrentUser {}
