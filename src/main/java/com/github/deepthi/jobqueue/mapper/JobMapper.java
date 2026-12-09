package com.github.deepthi.jobqueue.mapper;
import com.github.deepthi.jobqueue.entity.Job;

import org.springframework.stereotype.Component;

import com.github.deepthi.jobqueue.dto.JobResponse;

@Component
public class JobMapper {
	
	public JobResponse toResponse(Job job) {
		
		if (job == null) {
		    return null;
		}
	    JobResponse response = new JobResponse();

	    response.setId(job.getId());
	    response.setJobType(job.getJobType());
	    response.setPayload(job.getPayload());
	    response.setStatus(job.getStatus());
	    response.setPriority(job.getPriority());
	    response.setAttempts(job.getAttempts());
	    response.setMaxAttempts(job.getMaxAttempts());
	    response.setCreatedAt(job.getCreatedAt());
	    response.setUpdatedAt(job.getUpdatedAt());
	    response.setCompletedAt(job.getCompletedAt());

	    return response;
	}

}
