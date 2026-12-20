
package com.github.deepthi.jobqueue.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.github.deepthi.jobqueue.entity.Job;
import com.github.deepthi.jobqueue.repository.EmailDeliveryRepository;

@Service
public class EmailDeliveryService {

    private final EmailDeliveryRepository emailDeliveryRepository;

    public EmailDeliveryService(
            EmailDeliveryRepository emailDeliveryRepository) {
        this.emailDeliveryRepository = emailDeliveryRepository;
    }

    @Transactional
    public boolean deliverEmail(Job job) {

        if (!"EMAIL".equalsIgnoreCase(job.getJobType())) {
            throw new IllegalArgumentException(
                    "Unsupported job type: " + job.getJobType());
        }

        String recipient = (String) job.getPayload().get("to");
        String subject = (String) job.getPayload().get("subject");

        if (recipient == null || recipient.isBlank()
                || subject == null || subject.isBlank()) {
            throw new IllegalArgumentException(
                    "Email payload must contain 'to' and 'subject'.");
        }

        int inserted = emailDeliveryRepository.insertIfAbsent(
                UUID.randomUUID(),
                job.getId(),
                recipient,
                subject
        );

        if (inserted == 1) {
            System.out.println(
                    "EMAIL DELIVERED: to=" + recipient
                    + ", subject=" + subject);
            return true;
        }

        System.out.println(
                "DUPLICATE EMAIL PREVENTED for job: " + job.getId());

        return false;
    }
}
