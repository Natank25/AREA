package io.github.natank25.backend.connections;

/**
 * A provider's token endpoint gave no usable token. It has no cause on purpose: the messages of HTTP and parsing
 * errors may quote the provider's response, which can contain tokens.
 */
public class TokenRequestException extends RuntimeException {

    public enum Reason {
        /** The authorization code or the refresh token is no longer accepted. */
        INVALID_GRANT,
        /** The provider could not be reached or is failing; a later request may succeed. */
        UNAVAILABLE,
        /** The provider refused the request for another reason, or its response cannot be used. */
        REJECTED
    }

    private final Reason reason;

    TokenRequestException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
