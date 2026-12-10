package io.github.natank25.backend.common;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "area")
public class AreaProperties {

    private Worker worker = new Worker();

    public Worker getWorker() {
        return worker;
    }

    public void setWorker(Worker worker) {
        this.worker = worker;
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
}
