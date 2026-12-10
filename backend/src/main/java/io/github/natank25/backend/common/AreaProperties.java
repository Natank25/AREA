package io.github.natank25.backend.common;

import io.github.natank25.backend.workflow.WorkflowSettings;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "area")
public class AreaProperties {

    private Worker worker = new Worker();

    private Workflow workflow = new Workflow();

    public Worker getWorker() {
        return worker;
    }

    public void setWorker(Worker worker) {
        this.worker = worker;
    }

    public Workflow getWorkflow() {
        return workflow;
    }

    public void setWorkflow(Workflow workflow) {
        this.workflow = workflow;
    }

    /** Settings of the worker process, shared by every workflow. */
    public static class Worker {

        /** Delay between two looks at the job queue. */
        private Duration pollInterval = Duration.ofSeconds(1);

        /** Number of jobs one worker runs at the same time. */
        private int concurrency = 4;

        public Duration getPollInterval() {
            return pollInterval;
        }

        public void setPollInterval(Duration pollInterval) {
            this.pollInterval = pollInterval;
        }

        public int getConcurrency() {
            return concurrency;
        }

        public void setConcurrency(int concurrency) {
            this.concurrency = concurrency;
        }
    }

    /** Default workflow settings, used when a workflow version does not set its own. */
    public static class Workflow {

        private Duration stepTimeout = Duration.ofSeconds(30);

        private Duration lease = Duration.ofMinutes(2);

        private Duration retryBackoff = Duration.ofSeconds(30);

        private int maxAttempts = 3;

        private Duration scheduleInterval = Duration.ofHours(1);

        public Duration getStepTimeout() {
            return stepTimeout;
        }

        public void setStepTimeout(Duration stepTimeout) {
            this.stepTimeout = stepTimeout;
        }

        public Duration getLease() {
            return lease;
        }

        public void setLease(Duration lease) {
            this.lease = lease;
        }

        public Duration getRetryBackoff() {
            return retryBackoff;
        }

        public void setRetryBackoff(Duration retryBackoff) {
            this.retryBackoff = retryBackoff;
        }

        public int getMaxAttempts() {
            return maxAttempts;
        }

        public void setMaxAttempts(int maxAttempts) {
            this.maxAttempts = maxAttempts;
        }

        public Duration getScheduleInterval() {
            return scheduleInterval;
        }

        public void setScheduleInterval(Duration scheduleInterval) {
            this.scheduleInterval = scheduleInterval;
        }

        /** These defaults as a complete {@link WorkflowSettings}. */
        public WorkflowSettings toSettings() {
            return new WorkflowSettings(stepTimeout, lease, retryBackoff, maxAttempts, scheduleInterval);
        }
    }
}
