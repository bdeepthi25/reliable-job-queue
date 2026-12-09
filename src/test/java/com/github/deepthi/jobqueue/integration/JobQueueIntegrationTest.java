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
import com.github.deepthi.jobqueue.enums.JobStatus;
import com.github.deepthi.jobqueue.service.JobService;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import com.github.deepthi.jobqueue.repository.JobRepository;
import com.github.deepthi.jobqueue.repository.JobExecutionHistoryRepository;

@Testcontainers
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
public class JobQueueIntegrationTest {
	
    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17")
                    .withDatabaseName("jobqueue_test")
                    .withUsername("test")
                    .withPassword("test");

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

        JobResponse retrievedJob =
                jobService.getJobById(createdJob.getId());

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

                futures.add(executor.submit(() -> {
                    startLatch.await();
                    return jobService.claimNextJob(workerId);
                }));
            }

            startLatch.countDown();

            Set<UUID> claimedJobIds = new HashSet<>();

            for (Future<Optional<Job>> future : futures) {
                Optional<Job> claimedJob = future.get(30, TimeUnit.SECONDS);

                assertTrue(claimedJob.isPresent(), "Every worker should claim a job");

                claimedJobIds.add(claimedJob.get().getId());
            }

            assertEquals(20, claimedJobIds.size(),
                    "No two workers should claim the same job");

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
        jobExecutionHistoryRepository.deleteAll();
        jobRepository.deleteAll();
    }

}
