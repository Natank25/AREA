package io.github.natank25.backend.common;

import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Objects;
import java.util.ResourceBundle;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceResolvable;

/**
 * A message for the user, which the API returns in the language of the request.
 *
 * <p>The message is a code and its arguments. Its texts are in the message files: {@code messages.properties} in
 * English, the default language, and {@code messages_fr.properties} in French. The arguments fill the {@code {0}},
 * {@code {1}}... of the texts. An argument that is itself a {@code LocalizedMessage} is translated too. Pass numbers as
 * strings, so they are not formatted with the digit grouping of the language.
 */
public final class LocalizedMessage implements MessageSourceResolvable {

    // The English file alone: without fallback, the server's own language never replaces it.
    private static final String ENGLISH_FILE = "messages";
    private static final ResourceBundle.Control NO_FALLBACK =
            ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    private final String code;
    private final Object[] arguments;

    private LocalizedMessage(String code, Object[] arguments) {
        this.code = Objects.requireNonNull(code);
        this.arguments = arguments.clone();
    }

    /** @param code the key of the message in the message files, such as {@code error.workflow.notFound} */
    public static LocalizedMessage of(String code, Object... arguments) {
        return new LocalizedMessage(code, arguments);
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

    /** The code itself, shown when the message files lack it. {@code MessageFilesTests} forbids that. */
    @Override
    public String getDefaultMessage() {
        return code;
    }

    /** The text in the language of {@code locale}. */
    public String resolve(MessageSource messageSource, Locale locale) {
        return messageSource.getMessage(this, locale);
    }

    /**
     * The English text, with its arguments: for the logs and the exception messages, where no request gives a
     * language. Read from {@code messages.properties} directly, so it needs no Spring bean.
     */
    public String english() {
        Object[] englishArguments = Arrays.stream(arguments)
                .map(argument -> argument instanceof LocalizedMessage message ? message.english() : argument)
                .toArray();
        return new MessageFormat(englishPattern(), Locale.ENGLISH).format(englishArguments);
    }

    private String englishPattern() {
        try {
            return ResourceBundle.getBundle(ENGLISH_FILE, Locale.ROOT, NO_FALLBACK)
                    .getString(code);
        } catch (MissingResourceException exception) {
            return code;
        }
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LocalizedMessage message
                && code.equals(message.code)
                && Arrays.deepEquals(arguments, message.arguments);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code, Arrays.deepHashCode(arguments));
    }

    @Override
    public String toString() {
        return english();
    }
}
