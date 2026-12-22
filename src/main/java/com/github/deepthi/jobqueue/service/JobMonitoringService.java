
package com.github.deepthi.jobqueue.service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.github.deepthi.jobqueue.enums.ExecutionStatus;
import com.github.deepthi.jobqueue.enums.JobStatus;
import com.github.deepthi.jobqueue.repository.JobExecutionHistoryRepository;
import com.github.deepthi.jobqueue.repository.JobRepository;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;

@Service
public class JobMonitoringService {

    private static final Logger log =
            LoggerFactory.getLogger(JobMonitoringService.class);

    private final JobRepository jobRepository;

    private final JobExecutionHistoryRepository executionHistoryRepository;

    private final AtomicReference<MonitoringSnapshot> snapshot;

    public JobMonitoringService(
            JobRepository jobRepository,
            JobExecutionHistoryRepository executionHistoryRepository,
            MeterRegistry meterRegistry) {

        this.jobRepository = jobRepository;
        this.executionHistoryRepository = executionHistoryRepository;

        Map<JobStatus, Long> initialJobCounts =
                new EnumMap<>(JobStatus.class);

        for (JobStatus status : JobStatus.values()) {
            initialJobCounts.put(status, 0L);
        }

        Map<ExecutionStatus, Long> initialExecutionCounts =
                new EnumMap<>(ExecutionStatus.class);

        for (ExecutionStatus status : ExecutionStatus.values()) {
            initialExecutionCounts.put(status, 0L);
        }

        snapshot = new AtomicReference<>(
                new MonitoringSnapshot(
                        Map.copyOf(initialJobCounts),
                        Map.copyOf(initialExecutionCounts)));

        // Register job status gauges
        for (JobStatus status : JobStatus.values()) {

            meterRegistry.gauge(
                    "jobqueue.jobs",
                    List.of(Tag.of("status", status.name())),
                    snapshot,
                    current -> current.get().jobCounts().get(status));
        }

        // Register execution status gauges
        for (ExecutionStatus status : ExecutionStatus.values()) {

            meterRegistry.gauge(
                    "jobqueue.executions",
                    List.of(Tag.of("status", status.name())),
                    snapshot,
                    current -> current.get().executionCounts().get(status));
        }
    }

    // Refresh all monitoring statistics every 10 seconds
    @Scheduled(initialDelay = 0, fixedDelay = 10000)
    public void refreshMetrics() {

        try {

            Map<JobStatus, Long> jobCounts =
                    new EnumMap<>(JobStatus.class);

            Map<ExecutionStatus, Long> executionCounts =
                    new EnumMap<>(ExecutionStatus.class);

            for (JobStatus status : JobStatus.values()) {
                jobCounts.put(
                        status,
                        jobRepository.countByStatus(status));
            }

            for (ExecutionStatus status : ExecutionStatus.values()) {
                executionCounts.put(
                        status,
                        executionHistoryRepository.countByStatus(status));
            }

            // Publish all counts together after successful collection
            snapshot.set(
                    new MonitoringSnapshot(
                            Map.copyOf(jobCounts),
                            Map.copyOf(executionCounts)));

        } catch (RuntimeException exception) {

            log.warn(
                    "Failed to refresh job queue monitoring metrics. "
                    + "Previous metric values will be retained.",
                    exception);
        }
    }

    private record MonitoringSnapshot(
            Map<JobStatus, Long> jobCounts,
            Map<ExecutionStatus, Long> executionCounts) {
    }
}
