package com.github.deepthi.jobqueue.service;


import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.github.deepthi.jobqueue.repository.JobRepository;


import com.github.deepthi.jobqueue.dto.CreateJobRequest;
import com.github.deepthi.jobqueue.dto.JobResponse;
import com.github.deepthi.jobqueue.entity.Job;
import com.github.deepthi.jobqueue.enums.JobStatus;
import com.github.deepthi.jobqueue.mapper.JobMapper;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
public class JobService {
	
	 private final JobRepository jobRepository;
	    private final JobMapper jobMapper;

	    public JobService(JobRepository jobRepository, JobMapper jobMapper) {
	        this.jobRepository = jobRepository;
	        this.jobMapper = jobMapper;
	    }
	    
	    @Transactional
	    public JobResponse createJob(CreateJobRequest request) {

	    	if (request.getIdempotencyKey() != null &&
	    	        !request.getIdempotencyKey().isBlank()) {

	    	    Optional<Job> existingJob = jobRepository
	    	            .findByIdempotencyKey(request.getIdempotencyKey());

	    	    if (existingJob.isPresent()) {
	    	        return jobMapper.toResponse(existingJob.get());
	    	    }
	    	}
	    	
	    	Job job = new Job(
	    	        request.getJobType(),
	    	        request.getPayload(),
	    	        request.getPriority(),
	    	        request.getMaxAttempts(),
	    	        request.getIdempotencyKey()
	    	);
	    	Job savedJob = jobRepository.save(job);

	    	return jobMapper.toResponse(savedJob);
	    }
	    
	    public JobResponse getJobById(UUID id) {
	        Job job = jobRepository.findById(id)
	                .orElseThrow(() -> new RuntimeException("Job not found with id: " + id));

	        return jobMapper.toResponse(job);
	    }

	    public List<JobResponse> getJobsByStatus(JobStatus status) {
	        List<Job> jobs = jobRepository.findByStatus(status);

	        return jobs.stream()
	                .map(jobMapper::toResponse)
	                .toList();
	    }
	    
	    public List<JobResponse> getAllJobs() {
	        List<Job> jobs = jobRepository.findAll();

	        return jobs.stream()
	                .map(jobMapper::toResponse)
	                .toList();
	    }
	    
	    public Page<JobResponse> getAllJobs(Pageable pageable) {

	        Page<Job> jobs = jobRepository.findAll(pageable);

	        return jobs.map(jobMapper::toResponse);
	    }
	    
	    @Transactional
	    public JobResponse cancelJob(UUID id) {
	        Job job = jobRepository.findById(id)
	                .orElseThrow(() -> new RuntimeException("Job not found with id: " + id));

	        if (job.getStatus() == JobStatus.PROCESSING) {
	            throw new IllegalStateException("Cannot cancel a job that is currently processing");
	        }

	        if (job.getStatus() == JobStatus.COMPLETED ||
	                job.getStatus() == JobStatus.CANCELLED) {
	            throw new IllegalStateException("Job cannot be cancelled in its current status");
	        }

	        job.setStatus(JobStatus.CANCELLED);
	        job.setLockedBy(null);
	        job.setLockedUntil(null);
	        job.setLockToken(null);

	        return jobMapper.toResponse(jobRepository.save(job));
	    }

	    @Transactional
	    public JobResponse retryJob(UUID id) {
	        Job job = jobRepository.findById(id)
	                .orElseThrow(() -> new RuntimeException("Job not found with id: " + id));

	        if (job.getStatus() != JobStatus.DEAD &&
	                job.getStatus() != JobStatus.RETRY_WAIT) {
	            throw new IllegalStateException("Only DEAD or RETRY_WAIT jobs can be retried");
	        }

	        job.setStatus(JobStatus.PENDING);
	        job.setAttempts(0);
	        job.setNextExecutionAt(Instant.now());
	        job.setLastError(null);
	        job.setCompletedAt(null);
	        job.setLockedBy(null);
	        job.setLockedUntil(null);
	        job.setLockToken(null);
	        return jobMapper.toResponse(jobRepository.save(job));
	    }
	    
	    @Transactional
	    public Optional<Job> claimNextJob(String workerId) {

	        Optional<Job> optionalJob = jobRepository
	                .findNextJobToClaim()
	                .stream()
	                .findFirst();

	        if (optionalJob.isEmpty()) {
	            return Optional.empty();
	        }

	        Job job = optionalJob.get();

	        job.setStatus(JobStatus.PROCESSING);
	        job.setLockedBy(workerId);
	        job.setLockedUntil(Instant.now().plus(60, ChronoUnit.SECONDS));
	        job.setLockToken(UUID.randomUUID());

	        return Optional.of(jobRepository.save(job));
	    }
}
