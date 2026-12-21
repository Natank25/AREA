package io.github.natank25.backend.connectors;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OAuthDefinitionTests {

    private static final String URI = "https://accounts.example.test/oauth";

    @Test
    void rejectsAnEndpointWithoutHttps() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuthDefinition("http://example.test", URI, List.of("read"), Map.of()))
                .withMessageContaining("authorization URI");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuthDefinition(URI, "/token", List.of("read"), Map.of()))
                .withMessageContaining("token URI");
    }

    @Test
    void rejectsMissingScopes() {
        assertThatIllegalArgumentException().isThrownBy(() -> new OAuthDefinition(URI, URI, List.of(), Map.of()));
    }

    @Test
    void rejectsAParameterTheApiSetsItself() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new OAuthDefinition(URI, URI, List.of("read"), Map.of("state", "fixed")))
                .withMessageContaining("state is reserved");
    }
}
