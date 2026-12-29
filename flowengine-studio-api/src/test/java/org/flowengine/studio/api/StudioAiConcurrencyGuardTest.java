package org.flowengine.studio.api;

import org.flowengine.studio.application.ai.observability.StudioAiQueueMetricsSource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("dev")
@Tag("local")
class StudioAiConcurrencyGuardTest {

    @Test
    void limitsTenantAndUserAdmissions() {
        StudioAiConcurrencyGuard guard = StudioAiConcurrencyGuard.forTest(new StudioAiConcurrencyGuard.TestConfig(2, 2, 2, 1));
        try {
            StudioAiConcurrencyGuard.Admission first = guard.tryAcquire("tenant-a", "user-a");
            StudioAiConcurrencyGuard.Admission sameUser = guard.tryAcquire("tenant-a", "user-a");
            StudioAiConcurrencyGuard.Admission anotherUser = guard.tryAcquire("tenant-a", "user-b");

            assertNotNull(first);
            assertNull(sameUser);
            assertNotNull(anotherUser);

            first.close();
            anotherUser.close();
            StudioAiConcurrencyGuard.Admission retried = guard.tryAcquire("tenant-a", "user-a");
            assertNotNull(retried);
            retried.close();
        } finally {
            guard.shutdown();
        }
    }

    @Test
    void releasesAdmissionIdempotently() {
        StudioAiConcurrencyGuard guard = StudioAiConcurrencyGuard.forTest(new StudioAiConcurrencyGuard.TestConfig(1, 0, 1, 1));
        try {
            StudioAiConcurrencyGuard.Admission admission = guard.tryAcquire("tenant-a", "user-a");
            assertNotNull(admission);
            admission.close();
            admission.close();
            StudioAiConcurrencyGuard.Admission retried = guard.tryAcquire("tenant-a", "user-a");
            assertNotNull(retried);
            retried.close();
        } finally {
            guard.shutdown();
        }
    }

    @Test
    void rejectsWhenExecutorIsFullInsteadOfCreatingMoreThreads() throws Exception {
        StudioAiConcurrencyGuard guard = StudioAiConcurrencyGuard.forTest(new StudioAiConcurrencyGuard.TestConfig(1, 0, 2, 2));
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try {
            Future<?> running = guard.submit(() -> {
                started.countDown();
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                }
            });
            assertNotNull(running);
            assertNotNull(started.await(1, TimeUnit.SECONDS));
            assertThrows(RejectedExecutionException.class, () -> guard.submit(() -> { }));
            release.countDown();
            running.get(2, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            guard.shutdown();
        }
    }

    @Test
    void exposesQueueMetricsSourceForAlertEvaluation() {
        StudioAiConcurrencyGuard guard = StudioAiConcurrencyGuard.forTest(
                new StudioAiConcurrencyGuard.TestConfig(4, 8, 2, 2));
        try {
            StudioAiQueueMetricsSource source = guard;
            assertEquals(8, source.queueCapacity());
            assertEquals(0, source.queueSize());
            assertEquals(0, source.activeCount());
            assertEquals(0, guard.activeCount());
        } finally {
            guard.shutdown();
        }
    }
}
