package io.github.natank25.backend.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

/**
 * A notification for a user. A workflow step creates it, and the step's {@code (executionId,
 * nodeKey)} is unique, so running the step again does not create a second one.
 */
@Entity
@Table(schema = "notification", name = "notifications")
public class Notification {

    /** Most characters of a title, as checked by the database. */
    public static final int TITLE_MAX_LENGTH = 200;

    /** Most characters of a body, as checked by the database. */
    public static final int BODY_MAX_LENGTH = 4000;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID userId;

    /** Set to {@code null} by the database when the execution is deleted. */
    @Column(updatable = false)
    private UUID executionId;

    @Column(updatable = false)
    private String nodeKey;

    @Column(nullable = false, updatable = false)
    private String title;

    @Column(updatable = false)
    private String body;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant readAt;

    protected Notification() {}

    public Notification(UUID userId, UUID executionId, String nodeKey, String title, String body) {
        this.userId = userId;
        this.executionId = executionId;
        this.nodeKey = nodeKey;
        this.title = title;
        this.body = body;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getExecutionId() {
        return executionId;
    }

    public String getNodeKey() {
        return nodeKey;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public boolean isRead() {
        return readAt != null;
    }

    /** Marks the notification as read. A notification already read keeps its first read time. */
    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = now;
        }
    }
}
