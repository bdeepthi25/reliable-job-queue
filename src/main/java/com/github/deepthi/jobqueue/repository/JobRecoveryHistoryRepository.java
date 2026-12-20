package com.github.deepthi.jobqueue.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.github.deepthi.jobqueue.entity.JobRecoveryHistory;

public interface JobRecoveryHistoryRepository  extends JpaRepository<JobRecoveryHistory, UUID> {

    List<JobRecoveryHistory> findByJobIdOrderByRecoveredAtDesc(UUID jobId);

}