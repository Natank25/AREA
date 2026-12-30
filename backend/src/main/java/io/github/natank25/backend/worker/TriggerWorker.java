package io.github.natank25.backend.worker;

import io.github.natank25.backend.hooks.PolledTriggers;
import io.github.natank25.backend.hooks.TimerTriggers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Trigger side of the worker: turns triggers that are due into queued executions, which {@link
 * ExecutionWorker} then runs. It fires the timer triggers and polls the triggers of external services, in two
 * loops, so a slow service does not delay the timers.
 */
@Component
@Profile("worker")
public class TriggerWorker {

    private static final Logger LOG = LoggerFactory.getLogger(TriggerWorker.class);

    /** Bounds the work of one pass when many triggers are due at once; the rest wait for the next. */
    static final int MAX_FIRED_PER_PASS = 100;

    /** Bounds the polls of one pass: each one calls an external service. */
    static final int MAX_POLLED_PER_PASS = 20;

    private final TimerTriggers timerTriggers;
    private final PolledTriggers polledTriggers;

    public TriggerWorker(TimerTriggers timerTriggers, PolledTriggers polledTriggers) {
        this.timerTriggers = timerTriggers;
        this.polledTriggers = polledTriggers;
    }

    /** Fires the due timer triggers, each in its own transaction. */
    @Scheduled(fixedDelayString = "#{@areaProperties.worker.pollInterval.toMillis()}")
    public void fireDueTriggers() {
        try {
            int fired = 0;
            while (fired < MAX_FIRED_PER_PASS && timerTriggers.fireNextDue()) {
                fired++;
            }
        } catch (RuntimeException e) {
            LOG.warn("Could not fire due triggers", e);
        }
    }

    /** Polls the due triggers of external services, one at a time. */
    @Scheduled(fixedDelayString = "#{@areaProperties.worker.pollInterval.toMillis()}")
    public void pollDueTriggers() {
        try {
            int polled = 0;
            while (polled < MAX_POLLED_PER_PASS && polledTriggers.pollNextDue()) {
                polled++;
            }
        } catch (RuntimeException e) {
            LOG.warn("Could not poll due triggers", e);
        }
    }
}
