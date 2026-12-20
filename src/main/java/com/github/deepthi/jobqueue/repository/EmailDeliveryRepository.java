package com.github.deepthi.jobqueue.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.github.deepthi.jobqueue.entity.EmailDelivery;

public interface EmailDeliveryRepository  extends JpaRepository<EmailDelivery, UUID> {

    boolean existsByJobId(UUID jobId);
    @Modifying
    @Query(value = """
            INSERT INTO email_deliveries
                (id, job_id, recipient, subject, delivered_at)
            VALUES
                (:id, :jobId, :recipient, :subject, CURRENT_TIMESTAMP)
            ON CONFLICT (job_id) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(
            @Param("id") UUID id,
            @Param("jobId") UUID jobId,
            @Param("recipient") String recipient,
            @Param("subject") String subject
    );

}
