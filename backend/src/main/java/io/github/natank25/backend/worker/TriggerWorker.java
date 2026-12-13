package io.github.natank25.backend.worker;

import io.github.natank25.backend.hooks.TimerTriggers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Trigger side of the worker: turns triggers that are due into queued executions, which {@link
 * ExecutionWorker} then runs. Today it fires the timer triggers; triggers that poll a service will be
 * fired from here too.
 */
@Component
@Profile("worker")
public class TriggerWorker {

    private static final Logger LOG = LoggerFactory.getLogger(TriggerWorker.class);

    /** Bounds the work of one pass when many triggers are due at once; the rest wait for the next. */
    static final int MAX_FIRED_PER_PASS = 100;

    private final TimerTriggers timerTriggers;

    public TriggerWorker(TimerTriggers timerTriggers) {
        this.timerTriggers = timerTriggers;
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
}
