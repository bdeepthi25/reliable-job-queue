
package com.github.deepthi.jobqueue.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "email_deliveries",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_email_deliveries_job_id",
            columnNames = "job_id"
        )
    }
)
public class EmailDelivery {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false, unique = true)
    private Job job;

    @Column(name = "recipient", nullable = false, length = 255)
    private String recipient;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @Column(name = "delivered_at", nullable = false, updatable = false)
    private Instant deliveredAt;

    protected EmailDelivery() {
        // Required by JPA
    }

    public EmailDelivery(Job job, String recipient, String subject) {
        this.job = job;
        this.recipient = recipient;
        this.subject = subject;
    }

    @PrePersist
    protected void onCreate() {
        if (deliveredAt == null) {
            deliveredAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public Job getJob() {
        return job;
    }

    public String getRecipient() {
        return recipient;
    }

    public String getSubject() {
        return subject;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }
}
