package com.github.deepthi.jobqueue.integration;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.github.deepthi.jobqueue.dto.CreateJobRequest;
import com.github.deepthi.jobqueue.dto.JobResponse;
import com.github.deepthi.jobqueue.enums.ExecutionStatus;
import com.github.deepthi.jobqueue.enums.JobStatus;
import com.github.deepthi.jobqueue.service.EmailDeliveryService;
import com.github.deepthi.jobqueue.service.JobService;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.github.deepthi.jobqueue.entity.Job;
import com.github.deepthi.jobqueue.entity.JobExecutionHistory;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import com.github.deepthi.jobqueue.repository.JobRepository;
import com.github.deepthi.jobqueue.repository.EmailDeliveryRepository;
import com.github.deepthi.jobqueue.repository.JobExecutionHistoryRepository;

@Testcontainers
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
public class JobQueueIntegrationTest {

	@Autowired
	private EmailDeliveryRepository emailDeliveryRepository;

	@Autowired
	private EmailDeliveryService emailDeliveryService;

	@Container
	static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17").withDatabaseName("jobqueue_test")
			.withUsername("test").withPassword("test");

	@DynamicPropertySource
	static void configureProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", postgres::getJdbcUrl);
		registry.add("spring.datasource.username", postgres::getUsername);
		registry.add("spring.datasource.password", postgres::getPassword);
	}

	@Test
	void contextLoads() {
	}

	@Autowired
	private JobService jobService;

	@Test
	void shouldCreateAndRetrieveJob() {

		CreateJobRequest request = new CreateJobRequest();
		request.setJobType("EMAIL");
		request.setPayload(Map.of("to", "test@example.com"));
		request.setPriority(5);
		request.setMaxAttempts(3);
		request.setIdempotencyKey("integration-test-001");

		JobResponse createdJob = jobService.createJob(request);

		JobResponse retrievedJob = jobService.getJobById(createdJob.getId());

		assertNotNull(createdJob.getId());
		assertEquals("EMAIL", retrievedJob.getJobType());
		assertEquals(JobStatus.PENDING, retrievedJob.getStatus());
		assertEquals(5, retrievedJob.getPriority());
	}

	@Test
	void shouldAllowMultipleWorkersToClaimDifferentJobs() throws Exception {

		// Create 20 jobs
		for (int i = 1; i <= 20; i++) {
			CreateJobRequest request = new CreateJobRequest();
			request.setJobType("EMAIL");
			request.setPayload(Map.of("to", "test" + i + "@example.com"));
			request.setPriority(5);
			request.setMaxAttempts(3);
			request.setIdempotencyKey("concurrent-test-" + i);

			jobService.createJob(request);
		}

		int workerCount = 20;

		ExecutorService executor = Executors.newFixedThreadPool(workerCount);
		CountDownLatch startLatch = new CountDownLatch(1);

		List<Future<Optional<Job>>> futures = new ArrayList<>();

		try {
			// Start 20 workers together
			for (int i = 1; i <= workerCount; i++) {
				final String workerId = "worker-" + i;

//                futures.add(executor.submit(() -> {
//                    startLatch.await();
//                    return jobService.claimNextJob(workerId);
//                }));

				futures.add(executor.submit(() -> {

					startLatch.await();

					Optional<Job> claimedJob = Optional.empty();

					long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);

					while (claimedJob.isEmpty() && System.nanoTime() < deadline) {

						claimedJob = jobService.claimNextJob(workerId);

						if (claimedJob.isEmpty()) {
							Thread.sleep(10);
						}
					}

					return claimedJob;
				}));
			}

			startLatch.countDown();

			Set<UUID> claimedJobIds = new HashSet<>();

			for (Future<Optional<Job>> future : futures) {
				Optional<Job> claimedJob = future.get(30, TimeUnit.SECONDS);

				assertTrue(claimedJob.isPresent(), "Every worker should claim a job");

				claimedJobIds.add(claimedJob.get().getId());
			}

			assertEquals(20, claimedJobIds.size(), "No two workers should claim the same job");

		} finally {
			executor.shutdownNow();
		}
	}

	@Autowired
	private JobRepository jobRepository;

	@Autowired
	private JobExecutionHistoryRepository jobExecutionHistoryRepository;

	@BeforeEach
	void cleanDatabase() {
		emailDeliveryRepository.deleteAll();
		jobExecutionHistoryRepository.deleteAll();
		jobRepository.deleteAll();
	}

	@Test
	void shouldRetryJobWhenAttemptsAreBelowMaximum() {

		Job job = new Job("EMAIL", Map.of("to", "test@example.com"), 5, 3, "retry-test-001");

		jobRepository.save(job);

		JobExecutionHistory history = new JobExecutionHistory();
		history.setJob(job);
		history.setAttemptNumber(1);
		history.setWorkerId("worker-1");

		jobExecutionHistoryRepository.save(history);

		jobService.recordExecutionFailure(job.getId(), history.getId(),
				new RuntimeException("Email service unavailable"));

		Job updatedJob = jobRepository.findById(job.getId()).orElseThrow();

		JobExecutionHistory updatedHistory = jobExecutionHistoryRepository.findById(history.getId()).orElseThrow();

		assertEquals(1, updatedJob.getAttempts());
		assertEquals(JobStatus.PENDING, updatedJob.getStatus());
		assertEquals("Email service unavailable", updatedJob.getLastError());

		assertEquals(ExecutionStatus.FAILED, updatedHistory.getStatus());
		assertEquals("Email service unavailable", updatedHistory.getErrorMessage());
		assertNotNull(updatedHistory.getFinishedAt());
	}

	@Test
	void shouldApplyExponentialBackoffAfterEachFailure() {

		Job job = new Job("EMAIL", Map.of("to", "test@example.com"), 5, 4, "exponential-backoff-test-001");

		jobRepository.save(job);

		for (int attemptNumber = 1; attemptNumber <= 3; attemptNumber++) {

			JobExecutionHistory history = new JobExecutionHistory();
			history.setJob(job);
			history.setAttemptNumber(attemptNumber);
			history.setWorkerId("worker-1");

			jobExecutionHistoryRepository.save(history);

			Instant beforeFailure = Instant.now();

			jobService.recordExecutionFailure(job.getId(), history.getId(),
					new RuntimeException("Temporary failure " + attemptNumber));

			Instant afterFailure = Instant.now();

			Job updatedJob = jobRepository.findById(job.getId()).orElseThrow();

			long expectedDelaySeconds = 5L * (1L << (attemptNumber - 1));

			Instant earliestExpected = beforeFailure.plusSeconds(expectedDelaySeconds);

			Instant latestExpected = afterFailure.plusSeconds(expectedDelaySeconds);

			assertTrue(!updatedJob.getNextExecutionAt().isBefore(earliestExpected),
					"Retry delay is shorter than expected");

			assertTrue(!updatedJob.getNextExecutionAt().isAfter(latestExpected), "Retry delay is longer than expected");

			assertEquals(JobStatus.PENDING, updatedJob.getStatus());
		}
	}

	@Test
	void shouldMarkJobDeadAfterMaximumAttempts() {

		Job job = new Job("EMAIL", Map.of("to", "test@example.com"), 5, 2, "max-attempts-test-001");

		jobRepository.save(job);

		// First failure
		JobExecutionHistory firstHistory = new JobExecutionHistory();
		firstHistory.setJob(job);
		firstHistory.setAttemptNumber(1);
		firstHistory.setWorkerId("worker-1");
		jobExecutionHistoryRepository.save(firstHistory);

		jobService.recordExecutionFailure(job.getId(), firstHistory.getId(), new RuntimeException("First failure"));

		Job afterFirstFailure = jobRepository.findById(job.getId()).orElseThrow();

		assertEquals(1, afterFirstFailure.getAttempts());
		assertEquals(JobStatus.PENDING, afterFirstFailure.getStatus());

		// Second failure — maximum attempts reached
		JobExecutionHistory secondHistory = new JobExecutionHistory();
		secondHistory.setJob(job);
		secondHistory.setAttemptNumber(2);
		secondHistory.setWorkerId("worker-1");
		jobExecutionHistoryRepository.save(secondHistory);

		jobService.recordExecutionFailure(job.getId(), secondHistory.getId(), new RuntimeException("Second failure"));

		Job afterSecondFailure = jobRepository.findById(job.getId()).orElseThrow();

		assertEquals(2, afterSecondFailure.getAttempts());
		assertEquals(JobStatus.DEAD, afterSecondFailure.getStatus());
	}

	@Test
	void shouldHandleConcurrentSubmissionsWithSameIdempotencyKey() throws Exception {

		int requestCount = 3;

		ExecutorService executor = Executors.newFixedThreadPool(requestCount);

		CountDownLatch readyLatch = new CountDownLatch(requestCount);

		CountDownLatch startLatch = new CountDownLatch(1);

		try {
			List<Future<JobResponse>> futures = new ArrayList<>();

			for (int i = 0; i < requestCount; i++) {

				futures.add(executor.submit(() -> {

					CreateJobRequest request = new CreateJobRequest();
					request.setJobType("EMAIL");
					request.setPayload(Map.of("to", "concurrent@example.com"));
					request.setPriority(5);
					request.setMaxAttempts(3);
					request.setIdempotencyKey("concurrent-idempotency-test-001");

					readyLatch.countDown();
					startLatch.await();

					return jobService.createJob(request);
				}));
			}

			assertTrue(readyLatch.await(10, TimeUnit.SECONDS), "All threads should be ready");

			startLatch.countDown();

			Set<UUID> returnedJobIds = new HashSet<>();

			for (Future<JobResponse> future : futures) {
				JobResponse response = future.get(30, TimeUnit.SECONDS);

				assertNotNull(response.getId());
				returnedJobIds.add(response.getId());
			}

			assertEquals(1, returnedJobIds.size(), "All requests should return the same job ID");

			assertEquals(1, jobRepository.count(), "Only one job should be stored in the database");

		} finally {
			executor.shutdownNow();
		}
	}

	@Test
	void shouldPreventDuplicateEmailDeliveryForSameJob() {

		Job job = new Job("EMAIL", Map.of("to", "duplicate@example.com", "subject", "Idempotency Test"), 5, 3,
				"duplicate-email-test-001");

		job = jobRepository.saveAndFlush(job);

		boolean firstDelivery = emailDeliveryService.deliverEmail(job);

		boolean secondDelivery = emailDeliveryService.deliverEmail(job);

		assertTrue(firstDelivery, "First delivery should be recorded");

		assertFalse(secondDelivery, "Duplicate delivery should be prevented");

		assertEquals(1, emailDeliveryRepository.count(), "Only one email delivery record should exist");
	}

}
