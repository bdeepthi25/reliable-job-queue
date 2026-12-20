package com.github.deepthi.jobqueue.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.github.deepthi.jobqueue.dto.CreateJobRequest;
import com.github.deepthi.jobqueue.dto.JobResponse;
import com.github.deepthi.jobqueue.enums.JobStatus;
import com.github.deepthi.jobqueue.service.JobService;
import com.github.deepthi.jobqueue.worker.JobWorker;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.SortDefault;
import org.springframework.data.domain.Sort;

@RestController
@RequestMapping("/api/jobs")
public class JobController {

	private final JobService jobService;
	private final JobWorker jobWorker;

//	 public JobController(JobService jobService) {
//		    this.jobService = jobService;
//
//		}
	public JobController(JobService jobService, JobWorker jobWorker) {
		this.jobService = jobService;
		this.jobWorker = jobWorker;
	}

	@PostMapping
	public ResponseEntity<JobResponse> createJob(@Valid @RequestBody CreateJobRequest request) {

		JobResponse response = jobService.createJob(request);

		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@GetMapping("/{id}")
	public ResponseEntity<JobResponse> getJobById(@PathVariable UUID id) {

		JobResponse response = jobService.getJobById(id);

		return ResponseEntity.ok(response);
	}

	@GetMapping
	public ResponseEntity<Page<JobResponse>> getAllJobs(
			@PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

		Page<JobResponse> response = jobService.getAllJobs(pageable);

		return ResponseEntity.ok(response);
	}

	@PostMapping("/claim-next")
	public ResponseEntity<String> claimNextJob() {

		jobWorker.claimJob();

		return ResponseEntity.accepted().body("Job claim request submitted successfully");
	}

//	    @PostMapping("/test-worker")
//	    public ResponseEntity<String> testWorkerPool() {
//
//	        for (int i = 1; i <= 5; i++) {
//
//	            final int taskId = i;
//
//	            jobWorker.submitTask(() -> {
//
//	                System.out.println(
//	                    "Task " + taskId +
//	                    " executing on thread: " +
//	                    Thread.currentThread().getName()
//	                );
//
//	            });
//
//	        }
//
//	        return ResponseEntity.ok("5 tasks submitted successfully");
//	    }

	@GetMapping("/dead")
	public ResponseEntity<List<JobResponse>> getDeadJobs() {

		List<JobResponse> deadJobs = jobService.getJobsByStatus(JobStatus.DEAD);

		return ResponseEntity.ok(deadJobs);
	}

	@PostMapping("/{id}/replay")
	public ResponseEntity<JobResponse> replayJob(@PathVariable UUID id) {

		JobResponse response = jobService.retryJob(id);

		return ResponseEntity.ok(response);
	}
}
