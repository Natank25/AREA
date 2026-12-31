package io.github.natank25.backend.common;

/**
 * An exception whose message the API shows to the user in the language of the request. {@link #getMessage()} gives
 * the English text, for the logs and for the errors that the worker stores.
 */
public abstract class LocalizedException extends RuntimeException {

    private final transient LocalizedMessage localizedMessage;

    protected LocalizedException(LocalizedMessage localizedMessage) {
        super(localizedMessage.english());
        this.localizedMessage = localizedMessage;
    }

    public LocalizedMessage localizedMessage() {
        return localizedMessage;
    }
}
