package com.github.deepthi.jobqueue.entity;


import java.time.Instant;
import java.util.UUID;

import com.github.deepthi.jobqueue.enums.ExecutionStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "job_execution_history")
public class JobExecutionHistory {

	  @Id
	    @GeneratedValue(strategy = GenerationType.UUID)
	    @Column(name = "id", nullable = false, updatable = false)
	    private UUID id;

	    @ManyToOne(fetch = FetchType.LAZY, optional = false)
	    @JoinColumn(name = "job_id", nullable = false)
	    private Job job;

	    @Column(name = "attempt_number", nullable = false)
	    private Integer attemptNumber;

	    @Column(name = "worker_id", nullable = false, length = 100)
	    private String workerId;

	    @Column(name = "started_at", nullable = false, updatable = false)
	    private Instant startedAt;

	    @Column(name = "finished_at")
	    private Instant finishedAt;

	    @Enumerated(EnumType.STRING)
	    @Column(name = "status", nullable = false, length = 20)
	    private ExecutionStatus status = ExecutionStatus.PROCESSING;

	    @Column(name = "error_message", columnDefinition = "text")
	    private String errorMessage;

	    protected JobExecutionHistory() {
	        // Required by JPA
	    }

	    @PrePersist
	    protected void onCreate() {
	        if (startedAt == null) {
	            startedAt = Instant.now();
	        }
	    }

	    public UUID getId() {
	        return id;
	    }

	    public Job getJob() {
	        return job;
	    }

	    public void setJob(Job job) {
	        this.job = job;
	    }

	    public Integer getAttemptNumber() {
	        return attemptNumber;
	    }

	    public void setAttemptNumber(Integer attemptNumber) {
	        this.attemptNumber = attemptNumber;
	    }

	    public String getWorkerId() {
	        return workerId;
	    }

	    public void setWorkerId(String workerId) {
	        this.workerId = workerId;
	    }

	    public Instant getStartedAt() {
	        return startedAt;
	    }

	    public Instant getFinishedAt() {
	        return finishedAt;
	    }

	    public void setFinishedAt(Instant finishedAt) {
	        this.finishedAt = finishedAt;
	    }

	    public ExecutionStatus getStatus() {
	        return status;
	    }

	    public void setStatus(ExecutionStatus status) {
	        this.status = status;
	    }

	    public String getErrorMessage() {
	        return errorMessage;
	    }

	    public void setErrorMessage(String errorMessage) {
	        this.errorMessage = errorMessage;
	    }
}
