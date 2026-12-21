package io.github.natank25.backend.catalog;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.natank25.backend.connectors.google.GoogleService;
import io.github.natank25.backend.connectors.timer.TimerService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CatalogOAuthCheckTests {

    private final CatalogServiceRepository services = mock(CatalogServiceRepository.class);

    private final CatalogOAuthCheck check =
            new CatalogOAuthCheck(List.of(new GoogleService(), new TimerService()), services);

    @Test
    void acceptsRowsThatAgreeWithTheConnectors() {
        rows(true, false);

        assertThatCode(() -> check.run(null)).doesNotThrowAnyException();
    }

    @Test
    void rejectsARowThatContradictsItsConnector() {
        rows(false, false);
        assertThatThrownBy(() -> check.run(null)).hasMessageContaining("for google, but its connector declares");

        rows(true, true);
        assertThatThrownBy(() -> check.run(null)).hasMessageContaining("for timer, but its connector does not declare");
    }

    private void rows(boolean google, boolean timer) {
        when(services.findById("google")).thenReturn(Optional.of(new CatalogService("google", google)));
        when(services.findById("timer")).thenReturn(Optional.of(new CatalogService("timer", timer)));
    }
}
