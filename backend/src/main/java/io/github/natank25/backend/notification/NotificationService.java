package io.github.natank25.backend.notification;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the notifications of a user and lets them read, mark and delete them. Every method but
 * {@link #create} takes the owner: another user's notification is reported as not found.
 */
@Service
@Transactional(readOnly = true)
public class NotificationService {

    /** Newest first. The id breaks ties, so pages do not overlap when two notifications share a time. */
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /**
     * Creates a notification for {@code ownerId}, sent by the step {@code nodeKey} of {@code
     * executionId}. When that step already created one (it was run again after a timeout or a
     * crash), returns that one instead. Title and body must fit {@link Notification#TITLE_MAX_LENGTH}
     * and {@link Notification#BODY_MAX_LENGTH}.
     *
     * <p>Not transactional: when a concurrent run of the same step inserts first, the unique key
     * rejects this insert, and the existing row is read in a new transaction.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public NotificationView create(UUID ownerId, UUID executionId, String nodeKey, String title, String body) {
        Notification notification = new Notification(ownerId, executionId, nodeKey, title, body);
        if (executionId == null || nodeKey == null) {
            return NotificationView.of(notifications.saveAndFlush(notification));
        }
        return notifications
                .findByExecutionIdAndNodeKey(executionId, nodeKey)
                .map(NotificationView::of)
                .orElseGet(() -> insertOnce(notification));
    }

    private NotificationView insertOnce(Notification notification) {
        try {
            return NotificationView.of(notifications.saveAndFlush(notification));
        } catch (DataIntegrityViolationException exception) {
            return notifications
                    .findByExecutionIdAndNodeKey(notification.getExecutionId(), notification.getNodeKey())
                    .map(NotificationView::of)
                    .orElseThrow(() -> exception);
        }
    }

    /** Lists the owner's notifications, newest first, or only the unread ones. */
    public Page<NotificationView> list(UUID ownerId, boolean unreadOnly, Pageable pageable) {
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), NEWEST_FIRST);
        Page<Notification> page = unreadOnly
                ? notifications.findByUserIdAndReadAtIsNull(ownerId, newestFirst)
                : notifications.findByUserId(ownerId, newestFirst);
        return page.map(NotificationView::of);
    }

    public long unreadCount(UUID ownerId) {
        return notifications.countByUserIdAndReadAtIsNull(ownerId);
    }

    /**
     * Marks a notification as read. A notification already read keeps its first read time.
     *
     * @throws NotificationNotFoundException when it does not exist or belongs to another user
     */
    @Transactional
    public NotificationView markRead(UUID ownerId, UUID notificationId) {
        Notification notification = find(ownerId, notificationId);
        notification.markRead(now());
        return NotificationView.of(notification);
    }

    /** Marks every unread notification of the owner as read and returns how many changed. */
    @Transactional
    public int markAllRead(UUID ownerId) {
        return notifications.markAllRead(ownerId, now());
    }

    /**
     * Deletes a notification.
     *
     * @throws NotificationNotFoundException when it does not exist or belongs to another user
     */
    @Transactional
    public void delete(UUID ownerId, UUID notificationId) {
        notifications.delete(find(ownerId, notificationId));
    }

    /** The current time at the precision of {@code timestamptz}, so a view equals what is read back later. */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    private Notification find(UUID ownerId, UUID notificationId) {
        return notifications
                .findByIdAndUserId(notificationId, ownerId)
                .orElseThrow(() -> new NotificationNotFoundException(notificationId));
    }
}
