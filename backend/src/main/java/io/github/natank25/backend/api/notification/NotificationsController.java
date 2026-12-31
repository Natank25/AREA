package io.github.natank25.backend.api.notification;

import io.github.natank25.backend.api.auth.CurrentUser;
import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.notification.NotificationService;
import io.github.natank25.backend.notification.NotificationView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The notifications of the signed-in user. Another user's notification answers 404. */
@RestController
@RequestMapping(ApiRoutes.V1 + "/notifications")
@Profile("api")
public class NotificationsController {

    static final int MAX_PAGE_SIZE = 100;

    private final NotificationService notifications;

    public NotificationsController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    @Operation(
            summary = "List notifications",
            description =
                    "Returns the authenticated account's notifications, newest first, optionally only unread ones.",
            tags = "Notifications",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Notification page")
    @ApiResponse(responseCode = "400", description = "Invalid page or size")
    public ResponseEntity<NotificationPageResponse> list(
            @RequestParam(defaultValue = "false") boolean unread,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @CurrentUser User user) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST,
                    "error.pagination.invalid",
                    "page must be non-negative and size must be between 1 and {0}",
                    Integer.toString(MAX_PAGE_SIZE));
        }
        Page<NotificationView> found = notifications.list(user.getId(), unread, PageRequest.of(page, size));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new NotificationPageResponse(
                        found.getContent().stream()
                                .map(NotificationResponse::from)
                                .toList(),
                        found.getNumber(),
                        found.getSize(),
                        found.getTotalElements(),
                        found.getTotalPages()));
    }

    @GetMapping("/unread-count")
    @Operation(
            summary = "Count unread notifications",
            description = "Returns how many of the authenticated account's notifications are unread.",
            tags = "Notifications",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Unread notification count")
    public ResponseEntity<UnreadCountResponse> unreadCount(@CurrentUser User user) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new UnreadCountResponse(notifications.unreadCount(user.getId())));
    }

    @PostMapping("/{notificationId}/read")
    @Operation(
            summary = "Mark a notification as read",
            description = "Marks one notification as read. A notification already read keeps its first read time.",
            tags = "Notifications",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Notification marked as read")
    @ApiResponse(
            responseCode = "404",
            description = "Notification not found or does not belong to the authenticated account")
    public NotificationResponse markRead(@PathVariable UUID notificationId, @CurrentUser User user) {
        return NotificationResponse.from(notifications.markRead(user.getId(), notificationId));
    }

    @PostMapping("/read-all")
    @Operation(
            summary = "Mark all notifications as read",
            description = "Marks every unread notification of the authenticated account as read.",
            tags = "Notifications",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Number of notifications marked as read")
    public ReadAllResponse markAllRead(@CurrentUser User user) {
        return new ReadAllResponse(notifications.markAllRead(user.getId()));
    }

    @DeleteMapping("/{notificationId}")
    @Operation(
            summary = "Delete a notification",
            description = "Deletes one notification of the authenticated account.",
            tags = "Notifications",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "Notification deleted")
    @ApiResponse(
            responseCode = "404",
            description = "Notification not found or does not belong to the authenticated account")
    public ResponseEntity<Void> delete(@PathVariable UUID notificationId, @CurrentUser User user) {
        notifications.delete(user.getId(), notificationId);
        return ResponseEntity.noContent().build();
    }

    @Schema(description = "A notification sent to the authenticated account by one of its workflows")
    public record NotificationResponse(
            UUID id,

            @Schema(description = "The run that sent it; null when that run was deleted", nullable = true)
            UUID executionId,

            String title,
            @Schema(nullable = true) String body,
            Instant createdAt,

            @Schema(description = "When it was read; null while it is unread", nullable = true)
            Instant readAt) {

        static NotificationResponse from(NotificationView view) {
            return new NotificationResponse(
                    view.id(), view.executionId(), view.title(), view.body(), view.createdAt(), view.readAt());
        }
    }

    @Schema(description = "A page of notifications, newest first")
    public record NotificationPageResponse(
            List<NotificationResponse> notifications, int page, int size, long totalElements, int totalPages) {}

    @Schema(description = "Number of unread notifications")
    public record UnreadCountResponse(long count) {}

    @Schema(description = "Number of notifications that changed from unread to read")
    public record ReadAllResponse(int updated) {}
}
