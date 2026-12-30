/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiGatewayTests
 */

package io.github.natank25.backend.connectors.area.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.natank25.backend.connectors.StepException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class AiGatewayTests {

    private static final UUID USER = UUID.randomUUID();
    private static final String IDENTITY = "{provider=deterministic}";
    private static final String KEY = AiCache.key(IDENTITY, "classify", List.of("category"), "The server is down");

    private final AiClient client = mock(AiClient.class);
    private final AiCache cache = mock(AiCache.class);
    private final AiQuota quota = mock(AiQuota.class);
    private final AiGateway gateway = new AiGateway(client, cache, quota);

    @BeforeEach
    void knowTheProvider() throws StepException {
        when(client.identity()).thenReturn(IDENTITY);
    }

    @Test
    void anAnswerInTheCacheCallsNothingAndUsesNoQuota() throws StepException {
        when(cache.find(USER, KEY)).thenReturn(Optional.of(Map.of("category", "urgent")));

        assertThat(gateway.generate(USER, "classify", "The server is down", List.of("category")))
                .containsExactly(Map.entry("category", "urgent"));
        verifyNoInteractions(quota);
        verify(client, never()).generate(any(), any(), any());
    }

    @Test
    void newWorkTakesTheQuotaThenCallsThenStoresTheAnswer() throws StepException {
        when(cache.find(USER, KEY)).thenReturn(Optional.empty());
        when(client.generate("classify", "The server is down", List.of("category")))
                .thenReturn(Map.of("category", "urgent"));

        assertThat(gateway.generate(USER, "classify", "The server is down", List.of("category")))
                .containsExactly(Map.entry("category", "urgent"));
        InOrder order = inOrder(quota, client, cache);
        order.verify(quota).take(USER);
        order.verify(client).generate("classify", "The server is down", List.of("category"));
        order.verify(cache).put(USER, KEY, Map.of("category", "urgent"));
    }

    @Test
    void aReachedQuotaCallsNothing() throws StepException {
        when(cache.find(USER, KEY)).thenReturn(Optional.empty());
        doThrow(StepException.permanent("AI quota reached")).when(quota).take(USER);

        assertThatThrownBy(() -> gateway.generate(USER, "classify", "The server is down", List.of("category")))
                .hasMessage("AI quota reached");
        verify(client, never()).generate(any(), any(), any());
    }

    @Test
    void theKeyChangesWithTheProviderTheKeysAndTheText() {
        assertThat(AiCache.key("{provider=ollama}", "classify", List.of("category"), "The server is down"))
                .isNotEqualTo(KEY);
        assertThat(AiCache.key(IDENTITY, "classify", List.of("category"), "The server is up"))
                .isNotEqualTo(KEY);
        assertThat(AiCache.key(IDENTITY, "summarize", List.of("summary"), "The server is down"))
                .isNotEqualTo(KEY);
        assertThat(KEY).hasSize(64).doesNotContain("server");
    }
}
