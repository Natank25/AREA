package io.github.natank25.backend.common;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "area")
public class AreaProperties {

    /**
     * Address where browsers reach the API, such as {@code https://api.example.com}. The OAuth callbacks of service
     * connections are built from it. It must use HTTPS, except {@code http://127.0.0.1} for local development.
     */
    private String publicUrl;

    private Worker worker = new Worker();

    public String getPublicUrl() {
        return publicUrl;
    }

    public void setPublicUrl(String publicUrl) {
        this.publicUrl = publicUrl;
    }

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

        /**
         * How long a stopping worker lets its running jobs finish. Jobs still running after that are
         * left as they are and taken again once their lease expires. Keep it below the time the
         * container is given to stop.
         */
        private Duration shutdownGrace = Duration.ofSeconds(5);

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

        public Duration getShutdownGrace() {
            return shutdownGrace;
        }

        public void setShutdownGrace(Duration shutdownGrace) {
            this.shutdownGrace = shutdownGrace;
        }
    }
}
