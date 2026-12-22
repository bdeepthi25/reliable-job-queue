
package com.github.deepthi.jobqueue.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(
	    name = "job_recovery_history",
	    indexes = {
	        @Index(
	            name = "idx_recovery_history_job_recovered",
	            columnList = "job_id, recovered_at DESC"
	        )
	    }
	)
public class JobRecoveryHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false)
    private Job job;

    @Column(name = "recovery_action", nullable = false, length = 50)
    private String recoveryAction;

    @Column(name = "previous_status", nullable = false, length = 30)
    private String previousStatus;

    @Column(name = "recovered_at", nullable = false, updatable = false)
    private Instant recoveredAt;

    public JobRecoveryHistory() {
        // Required by JPA
    }

    @PrePersist
    protected void onCreate() {
        if (recoveredAt == null) {
            recoveredAt = Instant.now();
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

    public String getRecoveryAction() {
        return recoveryAction;
    }

    public void setRecoveryAction(String recoveryAction) {
        this.recoveryAction = recoveryAction;
    }

    public String getPreviousStatus() {
        return previousStatus;
    }

    public void setPreviousStatus(String previousStatus) {
        this.previousStatus = previousStatus;
    }

    public Instant getRecoveredAt() {
        return recoveredAt;
    }
}
