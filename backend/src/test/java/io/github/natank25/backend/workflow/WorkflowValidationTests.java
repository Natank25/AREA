package io.github.natank25.backend.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.common.LocalizedMessage;
import io.github.natank25.backend.connectors.TriggerCapability;
import io.github.natank25.backend.testsupport.Catalogs;
import io.github.natank25.backend.testsupport.ScriptedPolledTrigger;
import io.github.natank25.backend.testsupport.TestConnectorService;
import io.github.natank25.backend.workflow.WorkflowCreationService.NodeDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WorkflowValidationTests {

    private final WorkflowCreationService service = service();

    private static WorkflowCreationService service() {
        List<Object> beans = new ArrayList<>(Catalogs.productionBeans());
        beans.add(new TestConnectorService().testService());
        beans.add(new ScriptedPolledTrigger());
        return new WorkflowCreationService(
                null,
                null,
                null,
                Catalogs.of(beans),
                Catalogs.beanFactory(beans).getBeanProvider(TriggerCapability.class));
    }

    private static NodeDefinition action(String typeKey, Map<String, Object> config, String next) {
        return new NodeDefinition("start", NodeKind.TRIGGER, typeKey, config, next, null, null);
    }

    private static NodeDefinition reaction(String key, String typeKey, Map<String, Object> config, String next) {
        return new NodeDefinition(key, NodeKind.REACTION, typeKey, config, next, null, null);
    }

    private static NodeDefinition condition(Map<String, Object> config, String whenTrue, String whenFalse) {
        return new NodeDefinition("check", NodeKind.CONDITION, "area.contains", config, null, whenTrue, whenFalse);
    }

    private static Map<String, Object> notify(String title) {
        return Map.of("title", title);
    }

    private List<String> validate(NodeDefinition... nodes) {
        return service.validate(List.of(nodes)).stream()
                .map(LocalizedMessage::english)
                .toList();
    }

    @Test
    void acceptsAWorkflowReadingEarlierOutputs() {
        assertThat(validate(
                        action("area.manual", Map.of(), "check"),
                        condition(Map.of("value", "{{ start.subject }}", "contains", "urgent"), "first", null),
                        reaction("first", "area.notify", notify("{{ start.subject }}: {{ check.result }}"), "second"),
                        reaction("second", "area.notify", Map.of("title", "{{ first.notificationId }}"), null)))
                .isEmpty();
    }

    @Test
    void acceptsANotificationWithAnOptionalBody() {
        assertThat(validate(
                        action("area.manual", Map.of(), "send"),
                        reaction(
                                "send",
                                "area.notify",
                                Map.of("title", "Daily digest", "body", "{{ start.subject }}"),
                                null)))
                .isEmpty();
    }

    @Test
    void acceptsAReferenceForANonStringParameter() {
        assertThat(validate(
                        action("area.manual", Map.of(), "check"),
                        condition(
                                Map.of("value", "text", "contains", "x", "ignoreCase", "{{ start.flag }}"),
                                "first",
                                null),
                        reaction("first", "area.notify", notify("hi"), null)))
                .isEmpty();
    }

    @Test
    void rejectsAnUnknownType() {
        assertThat(validate(
                        action("area.manual", Map.of(), "send"), reaction("send", "google.send_mail", Map.of(), null)))
                .containsExactly("Node send uses unknown reaction type google.send_mail");
    }

    @Test
    void rejectsATypeUsedAsTheWrongKind() {
        assertThat(validate(
                        action("area.notify", notify("hi"), "send"),
                        reaction("send", "area.notify", notify("hi"), null)))
                .containsExactly("Node start uses unknown action type area.notify");
    }

    @Test
    void rejectsAMissingRequiredParameter() {
        assertThat(validate(action("area.manual", Map.of(), "send"), reaction("send", "area.notify", Map.of(), null)))
                .containsExactly("Node send: parameter title is required");
    }

    @Test
    void rejectsABlankRequiredParameter() {
        assertThat(validate(
                        action("area.manual", Map.of(), "send"), reaction("send", "area.notify", notify(" "), null)))
                .containsExactly("Node send: parameter title must not be blank");
    }

    @Test
    void rejectsAnUnknownParameter() {
        assertThat(validate(
                        action("area.manual", Map.of(), "send"),
                        reaction("send", "area.notify", Map.of("title", "hi", "to", "me"), null)))
                .containsExactly("Node send: unknown parameter to for area.notify");
    }

    @Test
    void rejectsAValueOfTheWrongType() {
        assertThat(validate(
                        action("area.manual", Map.of(), "check"),
                        condition(Map.of("value", "a", "contains", "b", "ignoreCase", "no"), "send", null),
                        reaction("send", "area.notify", notify("hi"), null)))
                .containsExactly("Node check: parameter ignoreCase must be a boolean");
        assertThat(validate(
                        action("area.manual", Map.of(), "send"),
                        reaction("send", "area.notify", Map.of("title", 3), null)))
                .containsExactly("Node send: parameter title must be a string");
    }

    @Test
    void rejectsAnInvalidSchedule() {
        assertThat(validate(
                        action("timer.every", Map.of("every", "hourly"), "send"),
                        reaction("send", "area.notify", notify("hi"), null)))
                .containsExactly("Node start: every must be an ISO-8601 duration, such as PT1H");
    }

    @Test
    void rejectsAnInvalidPolledTriggerConfig() {
        assertThat(validate(
                        action(ScriptedPolledTrigger.TYPE_KEY, Map.of("interval", "often"), "send"),
                        reaction("send", "area.notify", notify("hi"), null)))
                .containsExactly("Node start: test.interval");
    }

    @Test
    void rejectsReferencesToNodesThatDoNotRunBefore() {
        assertThat(validate(
                        action("area.manual", Map.of(), "send"),
                        reaction("send", "area.notify", notify("{{ send.id }}"), null)))
                .containsExactly("Node send references send, which is not a node that runs before it");
        assertThat(validate(
                        action("area.manual", Map.of(), "first"),
                        reaction("first", "area.notify", notify("{{ second.id }}"), "second"),
                        reaction("second", "area.notify", notify("hi"), null)))
                .containsExactly("Node first references second, which is not a node that runs before it");
        assertThat(validate(
                        action("area.manual", Map.of(), "send"),
                        reaction("send", "area.notify", notify("{{ ghost.x }}"), null)))
                .containsExactly("Node send references ghost, which is not a node that runs before it");
    }

    @Test
    void rejectsAReferenceToTheOtherBranch() {
        assertThat(validate(
                        action("area.manual", Map.of(), "check"),
                        condition(Map.of("value", "a", "contains", "b"), "yes", "no"),
                        reaction("yes", "area.notify", notify("hi"), null),
                        reaction("no", "area.notify", notify("{{ yes.id }}"), null)))
                .containsExactly("Node no references yes, which is not a node that runs before it");
    }

    @Test
    void findsReferencesInsideNestedValues() {
        assertThat(References.nodeKeys(Map.of(
                        "list",
                        List.of(Map.of("x", "{{ later.y }}")),
                        "text",
                        "{{start}} and {{ check.result.0 }}",
                        "number",
                        3)))
                .containsExactlyInAnyOrder("later", "start", "check");
    }

    @Test
    void rejectsAReferenceToAKeyThatTheNodeDoesNotPublish() {
        assertThat(validate(
                        action("area.manual", Map.of(), "first"),
                        reaction("first", "area.notify", notify("hi"), "second"),
                        reaction("second", "area.notify", notify("{{ first.nothing }}"), null)))
                .containsExactly("Node second references first.nothing, but first does not publish nothing");
        assertThat(validate(
                        action("timer.every", Map.of("every", "PT1H"), "send"),
                        reaction("send", "area.notify", notify("{{ start.every }}"), null)))
                .containsExactly("Node send references start.every, but start does not publish every");
        assertThat(validate(
                        action("timer.every", Map.of("every", "PT1H"), "send"),
                        reaction("send", "area.notify", notify("{{ start.firedAt }}"), null)))
                .isEmpty();
    }

    @Test
    void acceptsAnyKeyOfAnActionWithDynamicOutputs() {
        assertThat(validate(
                        action("area.manual", Map.of(), "send"),
                        reaction("send", "area.notify", notify("{{ start.anything.deeper }}"), null)))
                .isEmpty();
    }

    @Test
    void anAiNodeDeclaresTheKeysThatItPublishes() {
        assertThat(validate(
                        action("area.manual", Map.of(), "classify"),
                        reaction(
                                "classify",
                                "area.ai.classify",
                                Map.of("text", "{{ start.message }}", "outputs", "category"),
                                "send"),
                        reaction("send", "area.notify", notify("{{ classify.category }}"), null)))
                .isEmpty();
        assertThat(validate(
                        action("area.manual", Map.of(), "classify"),
                        reaction(
                                "classify",
                                "area.ai.classify",
                                Map.of("text", "{{ start.message }}", "outputs", "category, mood"),
                                null)))
                .containsExactly("Node classify declares mood, which area.ai.classify does not publish");
    }

    @Test
    void anAiNodeWithoutDeclarationPublishesTheOutputsOfItsType() {
        assertThat(validate(
                        action("area.manual", Map.of(), "summarize"),
                        reaction("summarize", "area.ai.summarize", Map.of("text", "{{ start.message }}"), "send"),
                        reaction("send", "area.notify", notify("{{ summarize.category }}"), null)))
                .containsExactly("Node send references summarize.category, but summarize does not publish category");
    }

    @Test
    void findsTheFullPathsOfTheReferences() {
        assertThat(References.paths(
                        Map.of("list", List.of("{{ start.subject }}"), "text", "{{start}} and {{ check.result.0 }}")))
                .containsExactlyInAnyOrder("start.subject", "start", "check.result.0");
    }

    @Test
    void rejectsAReferenceInTheActionConfig() {
        assertThat(validate(
                        action("timer.every", Map.of("every", "{{ start.every }}"), "send"),
                        reaction("send", "area.notify", notify("hi"), null)))
                .containsExactly("Node start: every must be an ISO-8601 duration, such as PT1H");
    }

    @Test
    void structuralErrorsComeFirst() {
        assertThat(validate(action("google.mail_received", Map.of(), null)))
                .containsExactly("A workflow must have at least one reaction");
    }
}
