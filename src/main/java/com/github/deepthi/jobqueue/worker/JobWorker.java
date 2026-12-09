
package com.github.deepthi.jobqueue.worker;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import com.github.deepthi.jobqueue.entity.Job;
import com.github.deepthi.jobqueue.service.JobService;

@Component
public class JobWorker {

    private static final Logger log =
            LoggerFactory.getLogger(JobWorker.class);

    private final ThreadPoolTaskExecutor taskExecutor;
    private final JobService jobService;

    public JobWorker(ThreadPoolTaskExecutor taskExecutor,
                     JobService jobService) {

        this.taskExecutor = taskExecutor;
        this.jobService = jobService;
    }

    public void submitTask(Runnable task) {
        taskExecutor.execute(task);
    }

    public void claimJob() {

        taskExecutor.execute(() -> {

            String workerId = Thread.currentThread().getName();

            Optional<Job> claimedJob = jobService.claimNextJob(workerId);

            if (claimedJob.isPresent()) {
                Job job = claimedJob.get();
                log.info("Worker {} claimed job {}", workerId, job.getId());

            } else {
                log.info("Worker {} found no available jobs", workerId);
            }
        });
    }
}
