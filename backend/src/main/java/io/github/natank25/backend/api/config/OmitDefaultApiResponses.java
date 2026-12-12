package io.github.natank25.backend.api.config;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Leaves out shared error responses that {@link ApiOpenApiConfiguration} would otherwise add to this endpoint, for
 * example a 403 on a bearer-secured endpoint that never checks whether the account is disabled.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface OmitDefaultApiResponses {

    /** The status codes to leave out, such as {@code "403"}. */
    String[] value();
}
