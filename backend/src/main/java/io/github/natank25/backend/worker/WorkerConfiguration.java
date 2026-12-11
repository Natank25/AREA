package io.github.natank25.backend.worker;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on Spring's {@code @Scheduled} loops of the worker process: {@link TriggerWorker} and {@link
 * ExecutionWorker}. They run independently, on the virtual-thread task scheduler.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@Profile("worker")
public class WorkerConfiguration {}
