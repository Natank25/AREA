package io.github.natank25.backend.common;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.hooks.WorkflowNotTriggerableException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.validation.DefaultMessageCodesResolver;
import org.springframework.validation.FieldError;

/** The message files of the API: every message has its French text, and every text can be formatted. */
class MessageFilesTests {

    // A message code in the code, such as "error.workflow.notFound". A code that ends with a dot is a prefix.
    private static final Pattern CODE = Pattern.compile("\"(error\\.[A-Za-z0-9.]+)\"");
    // The titles of the statuses, whose codes are built from the status.
    private static final String STATUS_TITLES = "error.title.status.";

    @Test
    void everyCodeOfTheCodeHasAFrenchText() throws IOException {
        Set<String> missing = new TreeSet<>(codesInSources());
        missing.removeAll(load("messages_fr.properties").stringPropertyNames());

        assertThat(missing).isEmpty();
    }

    @Test
    void everyFrenchErrorTextIsUsed() throws IOException {
        Set<String> unused = load("messages_fr.properties").stringPropertyNames().stream()
                .filter(key -> key.startsWith("error.") && !key.startsWith(STATUS_TITLES))
                .collect(Collectors.toCollection(TreeSet::new));
        unused.removeAll(codesInSources());

        assertThat(unused).isEmpty();
    }

    @Test
    void everyEnglishTextHasAFrenchText() throws IOException {
        assertThat(load("messages_fr.properties").stringPropertyNames())
                .containsAll(load("messages.properties").stringPropertyNames());
    }

    // MessageFormat reads a single apostrophe as the start of a quoted text, which it then prints without its
    // arguments.
    @Test
    void everyApostropheIsDoubled() throws IOException {
        for (String file : new String[] {"messages.properties", "messages_fr.properties"}) {
            Properties messages = load(file);
            Map<String, String> wrong = messages.stringPropertyNames().stream()
                    .filter(key -> messages.getProperty(key).replace("''", "").contains("'"))
                    .collect(Collectors.toMap(key -> key, messages::getProperty));

            assertThat(wrong).as(file).isEmpty();
        }
    }

    @Test
    void nestedMessagesAreTranslatedToo() {
        UUID workflowId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        LocalizedMessage message = new WorkflowNotTriggerableException(
                        workflowId, LocalizedMessage.of("error.workflow.reason.notManual", "its action is not manual"))
                .localizedMessage();

        assertThat(message.resolve(messageSource(), Locale.FRENCH))
                .isEqualTo("Le workflow " + workflowId + " ne peut pas être démarré : son action n'est pas manuelle");
        assertThat(message.resolve(messageSource(), Locale.ENGLISH))
                .isEqualTo("Workflow " + workflowId + " cannot be started: its action is not manual")
                .isEqualTo(message.english());
    }

    @Test
    void kindsAreTranslatedInsideTheirSentence() {
        LocalizedMessage message = LocalizedMessage.of(
                "error.workflow.unknownType",
                "Node {0} uses unknown {1} type {2}",
                "start",
                LocalizedMessage.of("error.workflow.kind.action", "action"),
                "timer.nope");

        assertThat(message.resolve(messageSource(), Locale.FRENCH))
                .isEqualTo("Le nœud start utilise un type d'action inconnu : timer.nope");
        assertThat(message.resolve(messageSource(), Locale.ENGLISH))
                .isEqualTo("Node start uses unknown action type timer.nope");
    }

    // The codes that Spring gives a @Pattern error of these fields, to check that the message files use them.
    @Test
    void patternErrorsOfTheRequestsHaveTheirOwnText() {
        ResourceBundleMessageSource messages = messageSource();

        assertThat(messages.getMessage(patternError("credentialsRequest", "username"), Locale.FRENCH))
                .isEqualTo("doit faire de 3 à 32 caractères parmi les lettres, les chiffres, _ . et -");
        assertThat(messages.getMessage(patternError("createWorkflowRequest", "nodes[0].key"), Locale.ENGLISH))
                .isEqualTo("must start with a letter, followed by at most 63 letters, digits or _");
        assertThat(messages.getMessage(patternError("validateWorkflowRequest", "nodes[2].kind"), Locale.FRENCH))
                .isEqualTo("doit valoir action, condition ou reaction");
    }

    private static FieldError patternError(String objectName, String field) {
        String[] codes =
                new DefaultMessageCodesResolver().resolveMessageCodes("Pattern", objectName, field, String.class);
        return new FieldError(
                objectName,
                field,
                "?",
                false,
                codes,
                // The field's name, as SpringValidatorAdapter gives it.
                new Object[] {new DefaultMessageSourceResolvable(new String[] {objectName + "." + field, field}, field)
                },
                "validator text");
    }

    // Set up as application-api.properties sets up the MessageSource of Spring Boot.
    private static ResourceBundleMessageSource messageSource() {
        ResourceBundleMessageSource messageSource = new ResourceBundleMessageSource();
        messageSource.setBasename("messages");
        messageSource.setDefaultEncoding(StandardCharsets.UTF_8.name());
        messageSource.setFallbackToSystemLocale(false);
        messageSource.setAlwaysUseMessageFormat(true);
        return messageSource;
    }

    private static Set<String> codesInSources() throws IOException {
        Set<String> codes = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher matcher = CODE.matcher(Files.readString(file));
                while (matcher.find()) {
                    if (!matcher.group(1).endsWith(".")) {
                        codes.add(matcher.group(1));
                    }
                }
            }
        }
        return codes;
    }

    private static Properties load(String file) throws IOException {
        Properties properties = new Properties();
        try (InputStream input = MessageFilesTests.class.getClassLoader().getResourceAsStream(file)) {
            assertThat(input).as(file).isNotNull();
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
