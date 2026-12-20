package com.github.deepthi.jobqueue.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.github.deepthi.jobqueue.repository.JobRepository;

import com.github.deepthi.jobqueue.dto.CreateJobRequest;
import com.github.deepthi.jobqueue.dto.JobResponse;
import com.github.deepthi.jobqueue.entity.Job;
import com.github.deepthi.jobqueue.entity.JobExecutionHistory;
import com.github.deepthi.jobqueue.entity.JobRecoveryHistory;
import com.github.deepthi.jobqueue.enums.ExecutionStatus;
import com.github.deepthi.jobqueue.enums.JobStatus;
import com.github.deepthi.jobqueue.exception.IdempotencyConflictException;
import com.github.deepthi.jobqueue.mapper.JobMapper;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.github.deepthi.jobqueue.repository.JobExecutionHistoryRepository;
import com.github.deepthi.jobqueue.repository.JobRecoveryHistoryRepository;

@Service
public class JobService {

	private static final long BASE_RETRY_DELAY_SECONDS = 5;

	private final JobRepository jobRepository;
	private final JobMapper jobMapper;
	private final JobExecutionHistoryRepository executionHistoryRepository;

	private final JobRecoveryHistoryRepository recoveryHistoryRepository;
	private final JobCreationService jobCreationService;

	public JobService(JobRepository jobRepository, JobMapper jobMapper,
			JobExecutionHistoryRepository executionHistoryRepository,
			JobRecoveryHistoryRepository recoveryHistoryRepository, JobCreationService jobCreationService) {

		this.jobRepository = jobRepository;
		this.jobMapper = jobMapper;
		this.executionHistoryRepository = executionHistoryRepository;
		this.recoveryHistoryRepository = recoveryHistoryRepository;
		this.jobCreationService = jobCreationService;
	}

	public JobResponse createJob(CreateJobRequest request) {

		String key = request.getIdempotencyKey();

		if (key == null || key.isBlank()) {
			return jobMapper.toResponse(jobCreationService.createNewJob(request));
		}

		Optional<Job> existingJob = jobRepository.findByIdempotencyKey(key);

		if (existingJob.isPresent()) {
			return returnExistingOrThrow(existingJob.get(), request);
		}

		try {
			Job savedJob = jobCreationService.createNewJob(request);
			return jobMapper.toResponse(savedJob);

		} catch (DataIntegrityViolationException exception) {

			Optional<Job> concurrentJob = jobRepository.findByIdempotencyKey(key);

			if (concurrentJob.isEmpty()) {
				throw exception;
			}

			return returnExistingOrThrow(concurrentJob.get(), request);
		}
	}

	private JobResponse returnExistingOrThrow(Job job, CreateJobRequest request) {

		boolean sameRequest = Objects.equals(job.getJobType(), request.getJobType())
				&& Objects.equals(job.getPayload(), request.getPayload())
				&& Objects.equals(job.getPriority(), request.getPriority())
				&& Objects.equals(job.getMaxAttempts(), request.getMaxAttempts());

		if (!sameRequest) {
			throw new IdempotencyConflictException("Idempotency key already exists with different request data.");
		}

		return jobMapper.toResponse(job);
	}

	public JobResponse getJobById(UUID id) {
		Job job = jobRepository.findById(id).orElseThrow(() -> new RuntimeException("Job not found with id: " + id));

		return jobMapper.toResponse(job);
	}

	public List<JobResponse> getJobsByStatus(JobStatus status) {
		List<Job> jobs = jobRepository.findByStatus(status);

		return jobs.stream().map(jobMapper::toResponse).toList();
	}

	public List<JobResponse> getAllJobs() {
		List<Job> jobs = jobRepository.findAll();

		return jobs.stream().map(jobMapper::toResponse).toList();
	}

	public Page<JobResponse> getAllJobs(Pageable pageable) {

		Page<Job> jobs = jobRepository.findAll(pageable);

		return jobs.map(jobMapper::toResponse);
	}

	@Transactional
	public JobResponse cancelJob(UUID id) {
		Job job = jobRepository.findById(id).orElseThrow(() -> new RuntimeException("Job not found with id: " + id));

		if (job.getStatus() == JobStatus.PROCESSING) {
			throw new IllegalStateException("Cannot cancel a job that is currently processing");
		}

		if (job.getStatus() == JobStatus.COMPLETED || job.getStatus() == JobStatus.CANCELLED) {
			throw new IllegalStateException("Job cannot be cancelled in its current status");
		}

		job.setStatus(JobStatus.CANCELLED);
		job.setLockedBy(null);
		job.setLockedUntil(null);
		job.setLockToken(null);

		return jobMapper.toResponse(jobRepository.save(job));
	}

	@Transactional
	public Optional<Job> claimNextJob(String workerId) {

		Optional<Job> optionalJob = jobRepository.findNextJobToClaim().stream().findFirst();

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

	@Transactional
	public JobExecutionHistory startExecutionHistory(UUID jobId, String workerId) {

		Job job = jobRepository.findById(jobId).orElseThrow(() -> new RuntimeException("Job not found: " + jobId));

		int nextAttemptNumber = executionHistoryRepository.findTopByJobIdOrderByAttemptNumberDesc(jobId)
				.map(history -> history.getAttemptNumber() + 1).orElse(1);

		JobExecutionHistory history = new JobExecutionHistory();

		history.setJob(job);
		history.setAttemptNumber(nextAttemptNumber);
		history.setWorkerId(workerId);
		history.setStatus(ExecutionStatus.PROCESSING);

		return executionHistoryRepository.save(history);
	}

	/*
	 * @Transactional public void recordExecutionFailure(UUID jobId, String
	 * workerId, Exception exception) { Job job = jobRepository.findById(jobId)
	 * .orElseThrow(() -> new RuntimeException("Job not found with id: " + jobId));
	 * int attemptNumber = job.getAttempts() + 1;* job.setAttempts(attemptNumber); job.setLastError(exception.getMessage());
	 * JobExecutionHistory history = new JobExecutionHistory(); history.setJob(job);
	 * history.setAttemptNumber(attemptNumber); history.setWorkerId(workerId);
	 * history.setStatus(ExecutionStatus.FAILED);
	 * history.setErrorMessage(exception.getMessage());
	 * history.setFinishedAt(Instant.now());
	 * executionHistoryRepository.save(history); jobRepository.save(job); }
	 */

	@Transactional
	public void recordExecutionFailure(UUID jobId, UUID historyId, Exception exception) {

		Job job = jobRepository.findById(jobId).orElseThrow(() -> new RuntimeException("Job not found: " + jobId));

		JobExecutionHistory history = executionHistoryRepository.findById(historyId)
				.orElseThrow(() -> new RuntimeException("Execution history not found: " + historyId));

		job.setAttempts(job.getAttempts() + 1);
		job.setLastError(exception.getMessage());
		if (job.getAttempts() < job.getMaxAttempts()) {

			long retryDelay = BASE_RETRY_DELAY_SECONDS * (long) Math.pow(2, job.getAttempts() - 1);

			job.setNextExecutionAt(Instant.now().plusSeconds(retryDelay));

			job.setStatus(JobStatus.PENDING);

		} else {
			job.setStatus(JobStatus.DEAD);
		}
		job.setLockedBy(null);
		job.setLockedUntil(null);
		job.setLockToken(null);

		history.setStatus(ExecutionStatus.FAILED);
		history.setErrorMessage(exception.getMessage());
		history.setFinishedAt(Instant.now());

		executionHistoryRepository.save(history);
		jobRepository.save(job);
	}

	@Transactional
	public JobResponse retryJob(UUID id) {

		Job job = jobRepository.findById(id).orElseThrow(() -> new RuntimeException("Job not found with id: " + id));

		if (job.getStatus() != JobStatus.DEAD && job.getStatus() != JobStatus.RETRY_WAIT) {

			throw new IllegalStateException("Only DEAD or RETRY_WAIT jobs can be retried");
		}

		// Record the recovery event
		JobRecoveryHistory recoveryHistory = new JobRecoveryHistory();

		recoveryHistory.setJob(job);
		recoveryHistory.setRecoveryAction("MANUAL_REPLAY");
		recoveryHistory.setPreviousStatus(job.getStatus().name());

		recoveryHistoryRepository.save(recoveryHistory);

		// Reset the job for execution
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
	public void recordExecutionSuccess(UUID jobId, UUID historyId) {

		Job job = jobRepository.findById(jobId).orElseThrow(() -> new RuntimeException("Job not found: " + jobId));

		JobExecutionHistory history = executionHistoryRepository.findById(historyId)
				.orElseThrow(() -> new RuntimeException("Execution history not found: " + historyId));

		job.setStatus(JobStatus.COMPLETED);
		job.setCompletedAt(Instant.now());

		job.setLockedBy(null);
		job.setLockedUntil(null);
		job.setLockToken(null);

		history.setStatus(ExecutionStatus.SUCCEEDED);
		history.setFinishedAt(Instant.now());

		executionHistoryRepository.save(history);
		jobRepository.save(job);
	}

	@Transactional
	public void recoverExpiredJobs() {

		List<Job> expiredJobs = jobRepository.findJobsWithExpiredLocks();

		for (Job job : expiredJobs) {

			String previousStatus = job.getStatus().name();

			Optional<JobExecutionHistory> latestHistory = executionHistoryRepository
					.findTopByJobIdOrderByAttemptNumberDesc(job.getId());

			String recoveryError = "Worker lease expired. Job recovered after worker crash.";

			if (latestHistory.isPresent()) {

				JobExecutionHistory history = latestHistory.get();

				if (history.getStatus() == ExecutionStatus.PROCESSING) {
					history.setStatus(ExecutionStatus.FAILED);
					history.setErrorMessage(recoveryError);
					history.setFinishedAt(Instant.now());

					executionHistoryRepository.save(history);
				}
			}

			job.setAttempts(job.getAttempts() + 1);
			job.setLastError(recoveryError);

			if (job.getAttempts() < job.getMaxAttempts()) {

				long retryDelay = BASE_RETRY_DELAY_SECONDS * (long) Math.pow(2, job.getAttempts() - 1);

				job.setNextExecutionAt(Instant.now().plusSeconds(retryDelay));

				job.setStatus(JobStatus.PENDING);

			} else {
				job.setStatus(JobStatus.DEAD);
			}

			job.setLockedBy(null);
			job.setLockedUntil(null);
			job.setLockToken(null);

			JobRecoveryHistory recoveryHistory = new JobRecoveryHistory();
			recoveryHistory.setJob(job);
			recoveryHistory.setRecoveryAction("WORKER_CRASH_RECOVERY");
			recoveryHistory.setPreviousStatus(previousStatus);

			recoveryHistoryRepository.save(recoveryHistory);
			jobRepository.save(job);
		}
	}

}
