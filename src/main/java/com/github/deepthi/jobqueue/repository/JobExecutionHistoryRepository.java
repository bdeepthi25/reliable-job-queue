package com.github.deepthi.jobqueue.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.github.deepthi.jobqueue.entity.JobExecutionHistory;

public interface JobExecutionHistoryRepository 
extends JpaRepository<JobExecutionHistory, UUID> {
	
	List<JobExecutionHistory> findByJobIdOrderByStartedAtDesc(UUID jobId);

    Optional<JobExecutionHistory> findTopByJobIdOrderByAttemptNumberDesc(UUID jobId);

}
