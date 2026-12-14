package io.github.natank25.backend.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.task.TaskSchedulingAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;

class SchedulerConfigurationTests {

    private static final int CONCURRENCY_LIMIT = 8;

    @Test
    void virtualThreadSchedulerUsesConfiguredConcurrencyLimit() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(TaskSchedulingAutoConfiguration.class))
                .withUserConfiguration(SchedulingConfiguration.class)
                .withPropertyValues(
                        "spring.threads.virtual.enabled=true",
                        "spring.task.scheduling.simple.concurrency-limit=" + CONCURRENCY_LIMIT)
                .run(context -> {
                    assertThat(context).hasSingleBean(TaskScheduler.class);
                    TaskScheduler taskScheduler = context.getBean(TaskScheduler.class);
                    assertThat(taskScheduler).isInstanceOf(SimpleAsyncTaskScheduler.class);

                    SimpleAsyncTaskScheduler scheduler = (SimpleAsyncTaskScheduler) taskScheduler;
                    assertThat(scheduler.getConcurrencyLimit()).isEqualTo(CONCURRENCY_LIMIT);

                    CountDownLatch taskStarted = new CountDownLatch(1);
                    AtomicBoolean taskRunsOnVirtualThread = new AtomicBoolean();
                    scheduler.execute(() -> {
                        taskRunsOnVirtualThread.set(Thread.currentThread().isVirtual());
                        taskStarted.countDown();
                    });

                    assertThat(taskStarted.await(5, TimeUnit.SECONDS)).isTrue();
                    assertThat(taskRunsOnVirtualThread).isTrue();
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    static class SchedulingConfiguration {}
}
