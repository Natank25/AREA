package io.github.natank25.backend.api.auth;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Resolves a {@link String} parameter to the raw token of the request's {@code Authorization: Bearer} header, without
 * looking up its session. The request is rejected with 401 when the header is missing or malformed. Prefer
 * {@link CurrentUser} unless the endpoint acts on the token itself.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface BearerToken {}
