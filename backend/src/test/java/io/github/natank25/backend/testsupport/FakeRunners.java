package io.github.natank25.backend.testsupport;

import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * Reactions for engine tests.
 *
 * <ul>
 *   <li>{@code test.echo} returns its resolved config and records the call.
 *   <li>{@code test.fail} fails without retry.
 *   <li>{@code test.flaky} fails with a retryable error until it has been called {@code failures}
 *       times in total (its config), then echoes.
 *   <li>{@code test.slow} sleeps for {@code millis}.
 *   <li>{@code test.slow.idempotent} does the same and declares itself idempotent.
 * </ul>
 */
@TestConfiguration(proxyBeanMethods = false)
@Import(TestConnectorService.class)
public class FakeRunners {

    public static final List<StepContext> CALLS = new CopyOnWriteArrayList<>();

    public static final AtomicInteger FLAKY_CALLS = new AtomicInteger();

    /** Runs at the start of every reaction call, so a test can act while the step runs. */
    public static volatile Consumer<StepContext> ON_CALL = context -> {};

    public static void reset() {
        CALLS.clear();
        FLAKY_CALLS.set(0);
        ON_CALL = context -> {};
    }

    @Bean
    ReactionRunner echoReaction() {
        return reaction("test.echo", context -> context.config());
    }

    @Bean
    ReactionRunner failingReaction() {
        return reaction("test.fail", context -> {
            throw StepException.permanent("Service refused the request");
        });
    }

    @Bean
    ReactionRunner flakyReaction() {
        return reaction("test.flaky", context -> {
            int failures = ((Number) context.config().getOrDefault("failures", 1)).intValue();
            if (FLAKY_CALLS.incrementAndGet() <= failures) {
                throw StepException.retryable("Service unavailable", null);
            }
            return context.config();
        });
    }

    @Bean
    ReactionRunner slowReaction() {
        return reaction("test.slow", FakeRunners::sleep);
    }

    @Bean
    ReactionRunner slowIdempotentReaction() {
        return reaction("test.slow.idempotent", true, FakeRunners::sleep);
    }

    private static Map<String, Object> sleep(StepContext context) {
        try {
            Thread.sleep(((Number) context.config().get("millis")).longValue());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return Map.of();
    }

    private static ReactionRunner reaction(String typeKey, Body body) {
        return reaction(typeKey, false, body);
    }

    private static ReactionRunner reaction(String typeKey, boolean idempotent, Body body) {
        return new ReactionRunner() {
            @Override
            public boolean idempotent() {
                return idempotent;
            }

            @Override
            public String typeKey() {
                return typeKey;
            }

            @Override
            public CapabilityDefinition definition() {
                return new CapabilityDefinition(typeKey, typeKey, "Test reaction.", List.of(), List.of(), true);
            }

            @Override
            public Map<String, Object> run(StepContext context) throws StepException {
                CALLS.add(context);
                ON_CALL.accept(context);
                return body.run(context);
            }
        };
    }

    @FunctionalInterface
    private interface Body {
        Map<String, Object> run(StepContext context) throws StepException;
    }
}
