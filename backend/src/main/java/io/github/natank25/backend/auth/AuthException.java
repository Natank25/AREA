package io.github.natank25.backend.auth;

import io.github.natank25.backend.common.LocalizedException;
import io.github.natank25.backend.common.LocalizedMessage;
import org.springframework.http.HttpStatus;

public class AuthException extends LocalizedException {

    private final HttpStatus status;

    /**
     * @param code the key of the message in the message files
     * @param defaultMessage the English text, see {@link LocalizedMessage}
     */
    public AuthException(HttpStatus status, String code, String defaultMessage, Object... arguments) {
        super(LocalizedMessage.of(code, defaultMessage, arguments));
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
