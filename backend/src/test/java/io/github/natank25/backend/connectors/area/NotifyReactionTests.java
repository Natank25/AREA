package io.github.natank25.backend.connectors.area;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import io.github.natank25.backend.notification.Notification;
import io.github.natank25.backend.notification.NotificationService;
import io.github.natank25.backend.notification.NotificationView;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NotifyReactionTests {

    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID EXECUTION = UUID.randomUUID();
    private static final UUID NOTIFICATION = UUID.randomUUID();

    private final NotificationService service = mock(NotificationService.class);
    private final NotifyReaction reaction = new NotifyReaction(service);

    @BeforeEach
    void returnANotification() {
        when(service.create(any(), any(), any(), anyString(), any()))
                .thenReturn(new NotificationView(NOTIFICATION, EXECUTION, "title", null, Instant.now(), null));
    }

    @Test
    void notifiesTheOwnerForTheStepAndReturnsTheNotificationId() throws StepException {
        Map<String, Object> output = reaction.run(context(Map.of("title", " Report sent ", "body", "To the team")));

        verify(service).create(OWNER, EXECUTION, "notify", "Report sent", "To the team");
        assertThat(output).containsExactly(Map.entry("notificationId", NOTIFICATION.toString()));
        assertThat(output.keySet())
                .containsExactlyInAnyOrderElementsOf(reaction.definition().outputs().stream()
                        .map(OutputDefinition::key)
                        .toList());
    }

    @Test
    void bodyIsOptionalAndABlankBodyIsStoredAsNone() throws StepException {
        reaction.run(context(Map.of("title", "Report sent")));
        reaction.run(context(Map.of("title", "Report sent", "body", "  ")));

        verify(service, times(2)).create(eq(OWNER), eq(EXECUTION), eq("notify"), eq("Report sent"), isNull());
    }

    @Test
    void valuesThatAreNotTextAreWrittenAsText() throws StepException {
        reaction.run(context(Map.of("title", 42, "body", true)));

        verify(service).create(OWNER, EXECUTION, "notify", "42", "true");
    }

    @Test
    void missingOrBlankTitleFailsWithoutRetry() {
        Map<String, Object> nullTitle = new HashMap<>();
        nullTitle.put("title", null);

        for (Map<String, Object> config :
                List.of(Map.<String, Object>of(), Map.<String, Object>of("title", "   "), nullTitle)) {
            assertThatThrownBy(() -> reaction.run(context(config)))
                    .isInstanceOf(StepException.class)
                    .hasMessage("area.notify needs a 'title'")
                    .matches(exception -> !((StepException) exception).isRetryable());
        }
        verifyNoInteractions(service);
    }

    @Test
    void longTextIsCutToTheLimits() throws StepException {
        reaction.run(context(Map.of(
                "title", "t".repeat(Notification.TITLE_MAX_LENGTH + 5),
                "body", "b".repeat(Notification.BODY_MAX_LENGTH + 5))));

        verify(service)
                .create(
                        OWNER,
                        EXECUTION,
                        "notify",
                        "t".repeat(Notification.TITLE_MAX_LENGTH),
                        "b".repeat(Notification.BODY_MAX_LENGTH));
    }

    @Test
    void cuttingNeverSplitsACharacter() {
        String emoji = "🔔"; // one character, two UTF-16 units

        assertThat(NotifyReaction.cut(emoji.repeat(3), 2)).isEqualTo(emoji.repeat(2));
        assertThat(NotifyReaction.cut("ab" + emoji, 3)).isEqualTo("ab" + emoji);
        assertThat(NotifyReaction.cut("ab" + emoji, 2)).isEqualTo("ab");
    }

    @Test
    void isIdempotent() {
        assertThat(reaction.idempotent()).isTrue();
        assertThat(reaction.typeKey()).isEqualTo("area.notify");
    }

    private static StepContext context(Map<String, Object> config) {
        return new StepContext(EXECUTION, OWNER, "notify", config);
    }
}
