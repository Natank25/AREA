package io.github.natank25.backend.worker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@Profile("worker")
public class WorkerScheduledPlaceholder {

    private static final Logger log = LoggerFactory.getLogger(WorkerScheduledPlaceholder.class);

    @Scheduled(fixedDelayString = "#{@areaProperties.worker.logInterval.toMillis()}")
    public void logPlaceholder() {
        log.info("Worker scheduled placeholder is running");
    }
}
