/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiReactionTests
 */

package io.github.natank25.backend.connectors.area.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import io.github.natank25.backend.connectors.area.AreaService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The two AI Reactions, with a fake client of the AI service. */
class AiReactionTests {

    private static final UUID OWNER = UUID.randomUUID();

    private final AiGateway client = mock(AiGateway.class);

    @Test
    void classifySendsTheTextAndPublishesTheCategory() throws StepException {
        when(client.generate(OWNER, "classify", "The server is down", List.of("category")))
                .thenReturn(Map.of("category", "urgent"));
        ClassifyReaction reaction = new ClassifyReaction(client);

        Map<String, Object> output = reaction.run(context(Map.of("text", "  The server is down ")));

        assertThat(output).containsExactly(Map.entry("category", "urgent"));
        assertThat(output.keySet())
                .containsExactlyElementsOf(declaredKeys(reaction.definition().outputs()));
    }

    @Test
    void summarizeSendsTheTextAndPublishesTheSummary() throws StepException {
        when(client.generate(OWNER, "summarize", "A long message", List.of("summary")))
                .thenReturn(Map.of("summary", "A long"));
        SummarizeReaction reaction = new SummarizeReaction(client);

        Map<String, Object> output = reaction.run(context(Map.of("text", "A long message")));

        assertThat(output).containsExactly(Map.entry("summary", "A long"));
        assertThat(output.keySet())
                .containsExactlyElementsOf(declaredKeys(reaction.definition().outputs()));
    }

    @Test
    void aNodeSendsTheKeysThatItDeclares() throws StepException {
        when(client.generate(OWNER, "classify", "hi", List.of("category"))).thenReturn(Map.of("category", "normal"));
        ClassifyReaction reaction = new ClassifyReaction(client);

        Map<String, Object> output = reaction.run(context(Map.of("text", "hi", "outputs", " category ")));

        assertThat(output).containsExactly(Map.entry("category", "normal"));
    }

    @Test
    void anEmptyTextIsPermanentAndCallsNothing() {
        ClassifyReaction reaction = new ClassifyReaction(client);

        assertThatThrownBy(() -> reaction.run(context(Map.of("text", "   "))))
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isFalse())
                .hasMessage("area.ai.classify needs a 'text'");
        verifyNoInteractions(client);
    }

    @Test
    void aFailureOfTheAiServiceGoesToTheEngine() throws StepException {
        when(client.generate(any(), any(), any(), any()))
                .thenThrow(new StepException("The AI service cannot be reached", true));
        SummarizeReaction reaction = new SummarizeReaction(client);

        assertThatThrownBy(() -> reaction.run(context(Map.of("text", "hi"))))
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isTrue());
        verify(client).generate(OWNER, "summarize", "hi", List.of("summary"));
    }

    @Test
    void bothReactionsAreIdempotentAndBelongToTheAreaService() {
        for (AiReaction reaction : List.of(new ClassifyReaction(client), new SummarizeReaction(client))) {
            assertThat(reaction.idempotent()).isTrue();
            assertThat(reaction.typeKey()).startsWith(AreaService.KEY + ".ai.");
            assertThat(reaction.definition().key()).isEqualTo(reaction.typeKey());
        }
    }

    @Test
    void aDryRunSendsTheTextAndTheDeclaredKeysAndRunsNothing() throws StepException {
        when(client.dryRun("classify", "{{ start.message }}", List.of("category")))
                .thenReturn(Map.of("promptVersion", "v1"));
        ClassifyReaction reaction = new ClassifyReaction(client);

        assertThat(reaction.dryRun(Map.of("text", "{{ start.message }}"))).containsEntry("promptVersion", "v1");
        verify(client, never()).generate(any(), any(), any(), any());
    }

    private static List<String> declaredKeys(List<OutputDefinition> outputs) {
        return outputs.stream().map(OutputDefinition::key).toList();
    }

    private static StepContext context(Map<String, Object> config) {
        return new StepContext(UUID.randomUUID(), OWNER, "node", config);
    }
}
