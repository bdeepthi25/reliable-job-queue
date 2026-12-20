package com.github.deepthi.jobqueue.worker;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.github.deepthi.jobqueue.service.JobService;

@Component
public class JobRecoveryScheduler {

    private final JobService jobService;

    public JobRecoveryScheduler(JobService jobService) {
        this.jobService = jobService;
    }

    @Scheduled(fixedDelay = 10000)
    public void recoverExpiredJobs() {
        jobService.recoverExpiredJobs();
    }
}