package io.github.natank25.backend.connectors.area;

import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import io.github.natank25.backend.notification.Notification;
import io.github.natank25.backend.notification.NotificationService;
import io.github.natank25.backend.notification.NotificationView;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Sends a notification to the owner of the workflow. Example: {@code {"title": "Daily digest", "body":
 * "{{ summary.text }}"}}. The title is required and the body is optional. Text longer than the limits
 * of {@link Notification} is cut instead of failing the step, so a long summary still notifies.
 * Output: {@code notificationId}.
 */
@Component
public class NotifyReaction implements ReactionRunner {

    public static final String TYPE_KEY = "area.notify";

    private final NotificationService notifications;

    public NotifyReaction(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Send notification",
                "Sends a notification to the owner of the workflow.",
                List.of(
                        ParameterDefinition.required(
                                "title",
                                "Title",
                                "string",
                                "Notification title; text longer than " + Notification.TITLE_MAX_LENGTH
                                        + " characters is cut."),
                        ParameterDefinition.optional(
                                "body",
                                "Body",
                                "string",
                                "Notification text; text longer than " + Notification.BODY_MAX_LENGTH
                                        + " characters is cut.")),
                List.of(new OutputDefinition(
                        "notificationId", "Notification", "string", "Identifier of the notification sent.")),
                List.of("notification", "message"));
    }

    /** A step run again finds the notification it already created (see {@link NotificationService#create}). */
    @Override
    public boolean idempotent() {
        return true;
    }

    @Override
    public Map<String, Object> run(StepContext context) throws StepException {
        String title = text(context.config().get("title"));
        if (title == null) {
            throw StepException.permanent("area.notify needs a 'title'");
        }
        String body = text(context.config().get("body"));
        NotificationView notification = notifications.create(
                context.ownerId(),
                context.executionId(),
                context.nodeKey(),
                cut(title, Notification.TITLE_MAX_LENGTH),
                body == null ? null : cut(body, Notification.BODY_MAX_LENGTH));
        return Map.of("notificationId", notification.id().toString());
    }

    /** The value as trimmed text, or {@code null} when it is missing or blank. */
    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().strip();
        return text.isEmpty() ? null : text;
    }

    /** Keeps the first {@code max} characters, counted as the database counts them (code points). */
    static String cut(String text, int max) {
        if (text.codePointCount(0, text.length()) <= max) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, max));
    }
}
