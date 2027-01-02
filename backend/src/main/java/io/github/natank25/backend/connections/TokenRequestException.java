package io.github.natank25.backend.connections;

import io.github.natank25.backend.common.LocalizedException;
import io.github.natank25.backend.common.LocalizedMessage;

/**
 * A provider's token endpoint gave no usable token. It has no cause on purpose: the messages of HTTP and parsing
 * errors may quote the provider's response, which can contain tokens.
 */
public class TokenRequestException extends LocalizedException {

    public enum Reason {
        /** The authorization code or the refresh token is no longer accepted. */
        INVALID_GRANT,
        /** The provider could not be reached or is failing; a later request may succeed. */
        UNAVAILABLE,
        /** The provider refused the request for another reason, or its response cannot be used. */
        REJECTED
    }

    private final Reason reason;

    TokenRequestException(Reason reason, LocalizedMessage message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
