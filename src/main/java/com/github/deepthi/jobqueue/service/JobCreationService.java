
package com.github.deepthi.jobqueue.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.github.deepthi.jobqueue.dto.CreateJobRequest;
import com.github.deepthi.jobqueue.entity.Job;
import com.github.deepthi.jobqueue.repository.JobRepository;

@Service
public class JobCreationService {

    private final JobRepository jobRepository;

    public JobCreationService(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    @Transactional
    public Job createNewJob(CreateJobRequest request) {

        Job job = new Job(
                request.getJobType(),
                request.getPayload(),
                request.getPriority(),
                request.getMaxAttempts(),
                request.getIdempotencyKey()
        );

        return jobRepository.saveAndFlush(job);
    }
}
