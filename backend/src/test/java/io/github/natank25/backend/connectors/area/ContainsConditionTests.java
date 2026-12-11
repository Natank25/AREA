package io.github.natank25.backend.connectors.area;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ContainsConditionTests {

    private final ContainsCondition condition = new ContainsCondition();

    @Test
    void ignoresCaseByDefault() throws StepException {
        assertThat(condition.evaluate(context(Map.of("value", "URGENT: server down", "contains", "urgent"))))
                .isTrue();
        assertThat(condition.evaluate(context(Map.of("value", "Weekly report", "contains", "urgent"))))
                .isFalse();
    }

    @Test
    void canBeCaseSensitive() throws StepException {
        assertThat(condition.evaluate(context(Map.of("value", "URGENT", "contains", "urgent", "ignoreCase", false))))
                .isFalse();
    }

    @Test
    void missingFieldsFailWithoutRetry() {
        assertThatThrownBy(() -> condition.evaluate(context(Map.of("value", "x"))))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isFalse());
    }

    private static StepContext context(Map<String, Object> config) {
        return new StepContext(UUID.randomUUID(), UUID.randomUUID(), "check", config);
    }
}
