package com.github.deepthi.jobqueue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;

import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;

public class CreateJobRequest {

	@NotBlank
	@Size(max = 100)
	private String jobType;

	@NotNull
	@NotEmpty
	private Map<String, Object> payload;

	@NotNull 
	@Min(0) 
	@Max(10)
	private Integer priority;

	@NotNull
	@Min(1)
	@Max(10)
	private Integer maxAttempts;

	@Size(max = 100)
	private String idempotencyKey;
	
	

	public String getJobType() {
		return jobType;
	}

	public void setJobType(String jobType) {
		this.jobType = jobType;
	}

	

	public Map<String, Object> getPayload() {
		return payload;
	}

	public void setPayload(Map<String, Object> payload) {
		this.payload = payload;
	}

	public Integer getPriority() {
		return priority;
	}

	public void setPriority(Integer priority) {
		this.priority = priority;
	}

	public Integer getMaxAttempts() {
		return maxAttempts;
	}

	public void setMaxAttempts(Integer maxAttempts) {
		this.maxAttempts = maxAttempts;
	}

	public String getIdempotencyKey() {
		return idempotencyKey;
	}

	public void setIdempotencyKey(String idempotencyKey) {
		this.idempotencyKey = idempotencyKey;
	}
}
