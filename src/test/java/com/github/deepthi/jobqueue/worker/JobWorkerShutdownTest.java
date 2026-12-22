package com.github.deepthi.jobqueue.worker;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.*;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import com.github.deepthi.jobqueue.config.WorkerConfig;
import com.github.deepthi.jobqueue.entity.Job;
import com.github.deepthi.jobqueue.entity.JobExecutionHistory;
import com.github.deepthi.jobqueue.service.EmailDeliveryService;
import com.github.deepthi.jobqueue.service.JobService;

class JobWorkerShutdownTest {

    private ThreadPoolTaskExecutor taskExecutor;

    private JobService jobService;

    private EmailDeliveryService emailDeliveryService;

    private JobWorker jobWorker;

    @BeforeEach
    void setUp() {

        taskExecutor = mock(ThreadPoolTaskExecutor.class);

        jobService = mock(JobService.class);

        emailDeliveryService = mock(EmailDeliveryService.class);

        jobWorker = new JobWorker(
                taskExecutor,
                jobService,
                emailDeliveryService);
    }

    @Test
    void shouldNotSubmitNewClaimAfterShutdown() {

        ContextClosedEvent event = mock(ContextClosedEvent.class);

        jobWorker.onShutdown(event);

        jobWorker.claimJob();

        verifyNoInteractions(taskExecutor);
        verifyNoInteractions(jobService);
        verifyNoInteractions(emailDeliveryService);
    }

    @Test
    void shouldSkipQueuedClaimWhenShutdownHasStarted() {

        jobWorker.claimJob();

        ArgumentCaptor<Runnable> taskCaptor =
                forClass(Runnable.class);

        verify(taskExecutor).execute(taskCaptor.capture());

        Runnable queuedTask = taskCaptor.getValue();

        assertNotNull(queuedTask);

        ContextClosedEvent event = mock(ContextClosedEvent.class);

        jobWorker.onShutdown(event);

        queuedTask.run();

        verifyNoInteractions(jobService);
        verifyNoInteractions(emailDeliveryService);
    }

    @Test
    void shouldCompleteInFlightJobDuringShutdown() {

        UUID jobId = UUID.randomUUID();
        UUID historyId = UUID.randomUUID();

        String workerId = Thread.currentThread().getName();

        Job job = mock(Job.class);

        JobExecutionHistory history =
                mock(JobExecutionHistory.class);

        ContextClosedEvent event = mock(ContextClosedEvent.class);

        when(job.getId()).thenReturn(jobId);

        when(history.getId()).thenReturn(historyId);

        when(jobService.claimNextJob(workerId))
                .thenReturn(Optional.of(job));

        when(jobService.startExecutionHistory(jobId, workerId))
                .thenReturn(history);

        // Simulate shutdown after execution has started.
        when(emailDeliveryService.deliverEmail(job))
                .thenAnswer(invocation -> {

                    jobWorker.onShutdown(event);

                    return true;
                });

        jobWorker.claimJob();

        ArgumentCaptor<Runnable> taskCaptor =
                forClass(Runnable.class);

        verify(taskExecutor).execute(taskCaptor.capture());

        taskCaptor.getValue().run();

        verify(emailDeliveryService).deliverEmail(job);

        verify(jobService)
                .recordExecutionSuccess(jobId, historyId);

        verify(jobService, never())
                .recordExecutionFailure(
                        eq(jobId),
                        eq(historyId),
                        any(Exception.class));
    }

    @Test
    void shouldWaitForRunningAndQueuedTasksDuringShutdown()
            throws Exception {

        ThreadPoolTaskExecutor executor =
                new WorkerConfig().taskExecutor();

        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.initialize();

        CountDownLatch runningTaskStarted = new CountDownLatch(1);

        CountDownLatch releaseRunningTask = new CountDownLatch(1);

        CountDownLatch tasksCompleted = new CountDownLatch(2);

        ExecutorService shutdownExecutor =
                Executors.newSingleThreadExecutor();

        try {

            executor.execute(() -> {

                runningTaskStarted.countDown();

                try {

                    releaseRunningTask.await();

                    tasksCompleted.countDown();

                } catch (InterruptedException exception) {

                    Thread.currentThread().interrupt();
                }
            });

            assertTrue(
                    runningTaskStarted.await(5, TimeUnit.SECONDS),
                    "First task should start");

            // This task must wait in the executor queue.
            executor.execute(() -> tasksCompleted.countDown());

            Future<?> shutdownFuture =
                    shutdownExecutor.submit(executor::shutdown);

            long deadline = System.nanoTime()
                    + TimeUnit.SECONDS.toNanos(5);

            while (!executor.getThreadPoolExecutor().isShutdown()
                    && System.nanoTime() < deadline) {

                Thread.sleep(10);
            }

            assertTrue(
                    executor.getThreadPoolExecutor().isShutdown(),
                    "Executor should begin shutdown");

            assertFalse(
                    shutdownFuture.isDone(),
                    "Shutdown should wait for the running task");

            releaseRunningTask.countDown();

            shutdownFuture.get(5, TimeUnit.SECONDS);

            assertTrue(
                    tasksCompleted.await(5, TimeUnit.SECONDS),
                    "Running and queued tasks should complete");

        } finally {

            releaseRunningTask.countDown();

            executor.shutdown();

            shutdownExecutor.shutdownNow();
        }
    }

    @Test
    void shouldWaitForClaimInProgressBeforeRegisteringShutdown()
            throws Exception {

        CountDownLatch claimStarted = new CountDownLatch(1);

        CountDownLatch releaseClaim = new CountDownLatch(1);

        CountDownLatch shutdownStarted = new CountDownLatch(1);

        ContextClosedEvent event = mock(ContextClosedEvent.class);

        when(jobService.claimNextJob(anyString()))
                .thenAnswer(invocation -> {

                    claimStarted.countDown();

                    if (!releaseClaim.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Timed out waiting to release claim");
                    }

                    return Optional.empty();
                });

        jobWorker.claimJob();

        ArgumentCaptor<Runnable> taskCaptor =
                forClass(Runnable.class);

        verify(taskExecutor).execute(taskCaptor.capture());

        ExecutorService testExecutor =
                Executors.newFixedThreadPool(2);

        try {

            Future<?> claimFuture =
                    testExecutor.submit(taskCaptor.getValue());

            assertTrue(
                    claimStarted.await(5, TimeUnit.SECONDS),
                    "Claim should start");

            Future<?> shutdownFuture =
                    testExecutor.submit(() -> {

                        shutdownStarted.countDown();

                        jobWorker.onShutdown(event);
                    });

            assertTrue(
                    shutdownStarted.await(5, TimeUnit.SECONDS),
                    "Shutdown should start");

            // Shutdown cannot complete while the claim holds the lock.
            assertThrows(
                    TimeoutException.class,
                    () -> shutdownFuture.get(
                            200, TimeUnit.MILLISECONDS));

            releaseClaim.countDown();

            claimFuture.get(5, TimeUnit.SECONDS);

            shutdownFuture.get(5, TimeUnit.SECONDS);

            verify(jobService, times(1))
                    .claimNextJob(anyString());

        } finally {

            releaseClaim.countDown();

            testExecutor.shutdownNow();
        }
    }

    @Test
    void shouldNotClaimAnotherJobAfterShutdownIsRegistered()
            throws Exception {

        ContextClosedEvent event = mock(ContextClosedEvent.class);

        // Submit two tasks before shutdown.
        jobWorker.claimJob();

        jobWorker.claimJob();

        ArgumentCaptor<Runnable> taskCaptor =
                forClass(Runnable.class);

        verify(taskExecutor, times(2))
                .execute(taskCaptor.capture());

        when(jobService.claimNextJob(anyString()))
                .thenReturn(Optional.empty());

        // First task claims normally.
        taskCaptor.getAllValues().get(0).run();

        // Register shutdown before the second task runs.
        jobWorker.onShutdown(event);

        ExecutorService testExecutor =
                Executors.newSingleThreadExecutor();

        try {

            Future<?> queuedTask =
                    testExecutor.submit(
                            taskCaptor.getAllValues().get(1));

            queuedTask.get(5, TimeUnit.SECONDS);

            // Only the first task should have claimed a job.
            verify(jobService, times(1))
                    .claimNextJob(anyString());

            verifyNoInteractions(emailDeliveryService);

            // New submissions must also be rejected.
            jobWorker.claimJob();

            verify(taskExecutor, times(2))
                    .execute(any(Runnable.class));

        } finally {

            testExecutor.shutdownNow();
        }
    }
}