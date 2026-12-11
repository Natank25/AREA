package io.github.natank25.backend.execution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReferenceResolverTests {

    private static final Map<String, Map<String, Object>> OUTPUTS = Map.of(
            "trigger",
            Map.of(
                    "subject",
                    "Server down",
                    "count",
                    3,
                    "sender",
                    Map.of("address", "ops@example.com"),
                    "labels",
                    List.of("inbox", "urgent"),
                    "text",
                    "{{ trigger.count }}"),
            "issue",
            Map.of("number", 42));

    @Test
    void wholeReferenceKeepsTheJsonType() throws Exception {
        Map<String, Object> resolved = ReferenceResolver.resolve(
                Map.of("count", "{{ trigger.count }}", "sender", "{{trigger.sender}}"), OUTPUTS);

        assertThat(resolved.get("count")).isEqualTo(3);
        assertThat(resolved.get("sender")).isEqualTo(Map.of("address", "ops@example.com"));
    }

    @Test
    void embeddedReferencesBecomeText() throws Exception {
        Map<String, Object> resolved = ReferenceResolver.resolve(
                Map.of(
                        "title",
                        "[{{ trigger.count }}] {{ trigger.subject }} #{{ issue.number }}",
                        "json",
                        "x={{ trigger.sender }}"),
                OUTPUTS);

        assertThat(resolved.get("title")).isEqualTo("[3] Server down #42");
        assertThat(resolved.get("json")).isEqualTo("x={\"address\":\"ops@example.com\"}");
    }

    @Test
    void nestedObjectsListsAndIndexesAreResolved() throws Exception {
        Map<String, Object> resolved = ReferenceResolver.resolve(
                Map.of("body", Map.of("to", List.of("{{ trigger.sender.address }}", "{{ trigger.labels.1 }}")), "n", 7),
                OUTPUTS);

        assertThat(resolved).isEqualTo(Map.of("body", Map.of("to", List.of("ops@example.com", "urgent")), "n", 7));
    }

    @Test
    void substitutedTextIsNotEvaluatedAgain() throws Exception {
        Map<String, Object> resolved =
                ReferenceResolver.resolve(Map.of("a", "{{ trigger.text }}", "b", "x {{ trigger.text }}"), OUTPUTS);

        assertThat(resolved.get("a")).isEqualTo("{{ trigger.count }}");
        assertThat(resolved.get("b")).isEqualTo("x {{ trigger.count }}");
    }

    @Test
    void textWithoutReferencesIsUnchanged() throws Exception {
        assertThat(ReferenceResolver.resolve(Map.of("a", "plain {{ not a reference"), OUTPUTS))
                .isEqualTo(Map.of("a", "plain {{ not a reference"));
    }

    @Test
    void missingNodeFieldOrNullFailsWithTheReference() {
        Map<String, Object> withNull = new HashMap<>();
        withNull.put("empty", null);

        assertThatThrownBy(() -> ReferenceResolver.resolve(Map.of("a", "{{ other.subject }}"), OUTPUTS))
                .isInstanceOf(MissingReferenceException.class)
                .hasMessage("No value for {{ other.subject }}");
        assertThatThrownBy(() -> ReferenceResolver.resolve(Map.of("a", "Re: {{ trigger.missing }}"), OUTPUTS))
                .isInstanceOf(MissingReferenceException.class)
                .hasMessageContaining("{{ trigger.missing }}");
        assertThatThrownBy(() -> ReferenceResolver.resolve(Map.of("a", "{{ x.empty }}"), Map.of("x", withNull)))
                .isInstanceOf(MissingReferenceException.class);
        assertThatThrownBy(() -> ReferenceResolver.resolve(Map.of("a", "{{ trigger.labels.5 }}"), OUTPUTS))
                .isInstanceOf(MissingReferenceException.class)
                .satisfies(e -> assertThat(((MissingReferenceException) e).isRetryable())
                        .isFalse());
    }

    @Test
    @SuppressWarnings("unchecked")
    void wholeReferenceIsACopyOfTheEarlierOutput() throws Exception {
        Map<String, Object> sender = new HashMap<>(Map.of("address", "ops@example.com"));
        List<Object> labels = new ArrayList<>(List.of("inbox"));
        Map<String, Map<String, Object>> outputs =
                Map.of("trigger", new HashMap<>(Map.of("sender", sender, "labels", labels)));

        Map<String, Object> resolved = ReferenceResolver.resolve(
                Map.of("whole", "{{ trigger }}", "labels", "{{ trigger.labels }}"), outputs);
        ((Map<String, Object>) resolved.get("whole")).put("added", true);
        ((Map<String, Object>) ((Map<String, Object>) resolved.get("whole")).get("sender")).put("address", "x");
        ((List<Object>) resolved.get("labels")).add("changed");

        assertThat(outputs.get("trigger")).doesNotContainKey("added");
        assertThat(sender).containsEntry("address", "ops@example.com");
        assertThat(labels).containsExactly("inbox");
    }
}
