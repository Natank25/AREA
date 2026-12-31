package io.github.natank25.backend.common;

import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceResolvable;

/**
 * A message for the user, which the API returns in the language of the request.
 *
 * <p>The message files ({@code messages*.properties}) translate its code. The English text given here is used when
 * no file has the code, and for logs and exception messages. Arguments fill the {@code {0}}, {@code {1}}... of the
 * text, in the {@link MessageFormat} syntax: a quote must be written {@code ''}. An argument that is itself a {@code
 * LocalizedMessage} is translated too. Pass numbers as strings, so they are not formatted with the digit grouping of
 * the language.
 */
public final class LocalizedMessage implements MessageSourceResolvable {

    private final String code;
    private final String defaultMessage;
    private final Object[] arguments;

    private LocalizedMessage(String code, String defaultMessage, Object[] arguments) {
        this.code = Objects.requireNonNull(code);
        this.defaultMessage = Objects.requireNonNull(defaultMessage);
        this.arguments = arguments.clone();
    }

    public static LocalizedMessage of(String code, String defaultMessage, Object... arguments) {
        return new LocalizedMessage(code, defaultMessage, arguments);
    }

    public String code() {
        return code;
    }

    @Override
    public String[] getCodes() {
        return new String[] {code};
    }

    @Override
    public Object[] getArguments() {
        return arguments.clone();
    }

    @Override
    public String getDefaultMessage() {
        return defaultMessage;
    }

    /** The text in the language of {@code locale}, or in English when the message files do not have it. */
    public String resolve(MessageSource messageSource, Locale locale) {
        return messageSource.getMessage(this, locale);
    }

    /** The English text, with its arguments. */
    public String english() {
        Object[] englishArguments = Arrays.stream(arguments)
                .map(argument -> argument instanceof LocalizedMessage message ? message.english() : argument)
                .toArray();
        return new MessageFormat(defaultMessage, Locale.ENGLISH).format(englishArguments);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LocalizedMessage message
                && code.equals(message.code)
                && defaultMessage.equals(message.defaultMessage)
                && Arrays.deepEquals(arguments, message.arguments);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code, defaultMessage, Arrays.deepHashCode(arguments));
    }

    @Override
    public String toString() {
        return english();
    }
}
