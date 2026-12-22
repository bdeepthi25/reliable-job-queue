package com.github.deepthi.jobqueue.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.github.deepthi.jobqueue.entity.Job;
import com.github.deepthi.jobqueue.enums.JobStatus;

public interface JobRepository extends JpaRepository<Job, UUID> {

	List<Job> findByStatus(JobStatus status);

	Optional<Job> findByIdempotencyKey(String idempotencyKey);

	long countByStatus(JobStatus status);
	
	@Query(value = """
			SELECT *
			FROM jobs
			WHERE status = 'PENDING'
			  AND next_execution_at <= CURRENT_TIMESTAMP
			ORDER BY priority DESC, next_execution_at ASC, created_at ASC
			LIMIT 1
			FOR UPDATE SKIP LOCKED
			""", nativeQuery = true)
	List<Job> findNextJobToClaim();

	@Query(value = """
			SELECT *
			FROM jobs
			WHERE status = 'PROCESSING'
			  AND locked_until < CURRENT_TIMESTAMP
			FOR UPDATE SKIP LOCKED
			""", nativeQuery = true)
	List<Job> findJobsWithExpiredLocks();
}
