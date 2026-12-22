
package com.github.deepthi.jobqueue.worker;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import com.github.deepthi.jobqueue.entity.Job;
import com.github.deepthi.jobqueue.entity.JobExecutionHistory;
import com.github.deepthi.jobqueue.service.EmailDeliveryService;
import com.github.deepthi.jobqueue.service.JobService;

@Component
public class JobWorker {

    private static final Logger log =
            LoggerFactory.getLogger(JobWorker.class);

    private final ThreadPoolTaskExecutor taskExecutor;
    private final JobService jobService;
    private final EmailDeliveryService emailDeliveryService;

    private volatile boolean shuttingDown = false;
    private final Object claimLock = new Object();
    public JobWorker(
            ThreadPoolTaskExecutor taskExecutor,
            JobService jobService,
            EmailDeliveryService emailDeliveryService) {

        this.taskExecutor = taskExecutor;
        this.jobService = jobService;
        this.emailDeliveryService = emailDeliveryService;
    }

    @EventListener
    public void onShutdown(ContextClosedEvent event) {

    	 synchronized (claimLock) {
             shuttingDown = true;
         }
        log.info("Shutdown started. Worker will stop claiming new jobs.");
    }
    public void submitTask(Runnable task) {
        taskExecutor.execute(task);
    }

    public void claimJob() {
        if (shuttingDown) {
            log.info("Skipping job submission during shutdown");
            return;
        }

        taskExecutor.execute(() -> {
        	 


            String workerId = Thread.currentThread().getName();

            Optional<Job> claimedJob ;

            synchronized (claimLock) {

                if (shuttingDown) {
                    log.info(
                            "Skipping queued job claim during shutdown");
                    return;
                }

                claimedJob = jobService.claimNextJob(workerId);
            }
            
            if (claimedJob.isEmpty()) {
                log.info("Worker {} found no available jobs", workerId);
                return;
            }

            Job job = claimedJob.get();

            log.info("Worker {} claimed job {}", workerId, job.getId());

            JobExecutionHistory history =
                    jobService.startExecutionHistory(job.getId(), workerId);

            try {

                emailDeliveryService.deliverEmail(job);

                jobService.recordExecutionSuccess(
                        job.getId(),
                        history.getId()
                );

                log.info("Worker {} completed job {}", workerId, job.getId());

            } catch (Exception exception) {

                jobService.recordExecutionFailure(
                        job.getId(),
                        history.getId(),
                        exception
                );

                log.error(
                        "Worker {} failed to execute job {}",
                        workerId,
                        job.getId(),
                        exception
                );
            }
        });
    }
}
