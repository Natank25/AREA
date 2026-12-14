package io.github.natank25.backend.notification;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.natank25.backend.hooks.ManualTrigger;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class NotificationServiceTests extends EngineIntegrationTest {

    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 20);

    @Autowired
    private NotificationService service;

    @Autowired
    private NotificationRepository notifications;

    @Autowired
    private ManualTrigger manualTrigger;

    private UUID execution(UUID owner) {
        TestWorkflow workflow = workflow(owner, trigger("area.manual", null));
        return manualTrigger.fire(owner, workflow.workflowId(), Map.of());
    }

    private NotificationView notify(UUID owner, String title) {
        return service.create(owner, null, null, title, null);
    }

    @Test
    void createsANotificationLinkedToItsStep() {
        UUID owner = user();
        UUID executionId = execution(owner);

        NotificationView created = service.create(owner, executionId, "notify", "Report sent", "To the team");

        assertThat(created.executionId()).isEqualTo(executionId);
        assertThat(created.title()).isEqualTo("Report sent");
        assertThat(created.body()).isEqualTo("To the team");
        assertThat(created.createdAt()).isNotNull();
        assertThat(created.readAt()).isNull();
        Notification stored = notifications.findById(created.id()).orElseThrow();
        assertThat(stored.getUserId()).isEqualTo(owner);
        assertThat(stored.getCreatedAt()).isEqualTo(created.createdAt());
    }

    @Test
    void creatingTwiceForTheSameStepReturnsTheFirstNotification() {
        UUID owner = user();
        UUID executionId = execution(owner);

        NotificationView first = service.create(owner, executionId, "notify", "First", null);
        NotificationView second = service.create(owner, executionId, "notify", "Second", null);

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(second.title()).isEqualTo("First");
        assertThat(service.list(owner, false, FIRST_PAGE).getTotalElements()).isEqualTo(1);
    }

    @Test
    void concurrentRunsOfTheSameStepCreateOneNotification() throws Exception {
        UUID owner = user();
        UUID executionId = execution(owner);
        int runs = 8;
        CountDownLatch start = new CountDownLatch(1);
        Callable<UUID> create = () -> {
            start.await();
            return service.create(owner, executionId, "notify", "Report sent", null)
                    .id();
        };

        List<UUID> ids;
        try (ExecutorService pool = Executors.newFixedThreadPool(runs)) {
            List<Future<UUID>> futures =
                    IntStream.range(0, runs).mapToObj(i -> pool.submit(create)).toList();
            start.countDown();
            ids = futures.stream()
                    .map(future -> {
                        try {
                            return future.get();
                        } catch (Exception exception) {
                            throw new AssertionError(exception);
                        }
                    })
                    .toList();
        }

        assertThat(ids).hasSize(runs).containsOnly(ids.getFirst());
        assertThat(service.list(owner, false, FIRST_PAGE).getTotalElements()).isEqualTo(1);
    }

    @Test
    void otherStepsOfTheSameExecutionCreateTheirOwnNotification() {
        UUID owner = user();
        UUID executionId = execution(owner);

        NotificationView first = service.create(owner, executionId, "notify", "First", null);
        NotificationView second = service.create(owner, executionId, "notify-team", "Second", null);

        assertThat(second.id()).isNotEqualTo(first.id());
    }

    @Test
    void listsTheOwnersNotificationsNewestFirst() {
        UUID owner = user();
        UUID first = notify(owner, "First").id();
        UUID second = notify(owner, "Second").id();
        UUID third = notify(owner, "Third").id();
        notify(user(), "Someone else's");

        Page<NotificationView> page = service.list(owner, false, FIRST_PAGE);

        assertThat(page.getContent()).extracting(NotificationView::id).containsExactlyInAnyOrder(first, second, third);
        assertThat(page.getContent())
                .isSortedAccordingTo(
                        Comparator.comparing(NotificationView::createdAt).reversed());
    }

    @Test
    void listsOneSizedPagesWithoutOverlap() {
        UUID owner = user();
        notify(owner, "First");
        notify(owner, "Second");
        notify(owner, "Third");

        List<UUID> ids = IntStream.range(0, 3)
                .mapToObj(page -> service.list(owner, false, PageRequest.of(page, 1)))
                .flatMap(page -> page.getContent().stream())
                .map(NotificationView::id)
                .toList();

        assertThat(ids).doesNotHaveDuplicates().hasSize(3);
        assertThat(service.list(owner, false, PageRequest.of(0, 1)).getTotalPages())
                .isEqualTo(3);
    }

    @Test
    void listsOnlyUnreadNotificationsAndCountsThem() {
        UUID owner = user();
        UUID read = notify(owner, "Read").id();
        UUID unread = notify(owner, "Unread").id();
        service.markRead(owner, read);

        assertThat(service.list(owner, true, FIRST_PAGE).getContent())
                .extracting(NotificationView::id)
                .containsExactly(unread);
        assertThat(service.unreadCount(owner)).isEqualTo(1);
    }

    @Test
    void markingAsReadKeepsTheFirstReadTime() {
        UUID owner = user();
        UUID id = notify(owner, "Report sent").id();

        Instant firstRead = service.markRead(owner, id).readAt();
        Instant secondRead = service.markRead(owner, id).readAt();

        assertThat(firstRead).isNotNull();
        assertThat(secondRead).isEqualTo(firstRead);
    }

    @Test
    void marksAllOfTheOwnersNotificationsAsRead() {
        UUID owner = user();
        UUID other = user();
        notify(owner, "First");
        notify(owner, "Second");
        service.markRead(owner, notify(owner, "Already read").id());
        notify(other, "Someone else's");

        assertThat(service.markAllRead(owner)).isEqualTo(2);
        assertThat(service.unreadCount(owner)).isZero();
        assertThat(service.unreadCount(other)).isEqualTo(1);
        assertThat(service.markAllRead(owner)).isZero();
    }

    @Test
    void deletesANotification() {
        UUID owner = user();
        UUID id = notify(owner, "Report sent").id();

        service.delete(owner, id);

        assertThat(notifications.existsById(id)).isFalse();
    }

    @Test
    void anotherUsersNotificationIsNotFound() {
        UUID owner = user();
        UUID other = user();
        UUID id = notify(owner, "Report sent").id();

        assertThatThrownBy(() -> service.markRead(other, id)).isInstanceOf(NotificationNotFoundException.class);
        assertThatThrownBy(() -> service.delete(other, id)).isInstanceOf(NotificationNotFoundException.class);
        assertThat(notifications.findById(id).orElseThrow().isRead()).isFalse();
    }

    @Test
    void missingNotificationIsNotFound() {
        UUID owner = user();

        assertThatThrownBy(() -> service.markRead(owner, UUID.randomUUID()))
                .isInstanceOf(NotificationNotFoundException.class);
        assertThatThrownBy(() -> service.delete(owner, UUID.randomUUID()))
                .isInstanceOf(NotificationNotFoundException.class);
    }
}
