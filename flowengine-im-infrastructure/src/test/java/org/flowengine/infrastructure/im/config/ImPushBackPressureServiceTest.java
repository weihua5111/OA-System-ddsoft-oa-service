package org.flowengine.infrastructure.im.config;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 背压 Map 清理 / 阻塞超时单测（无 Redis）。
 */
@Tag("dev")
@Tag("local")
class ImPushBackPressureServiceTest {

    private ImPushBackPressureService service;

    @BeforeEach
    void setUp() {
        ImDynamicConfigService dynamic = new ImDynamicConfigService();
        service = new ImPushBackPressureService(new SimpleMeterRegistry(), dynamic);
        service.init();
    }

    @Test
    void pruneIdleUserMapsRemovesZeroPending() {
        service.incrementPending("u1", 2);
        service.decrementPending("u1", 2);
        service.incrementPending("u2", 1);
        service.pruneIdleUserMaps();
        assertEquals(0, service.getUserPendingCount("u1"));
        assertEquals(1, service.getUserPendingCount("u2"));
        assertEquals(1, service.getStats().activeUserCount());
    }

    @Test
    void cleanupStaleBlocksRemovesOldEntries() throws Exception {
        assertTrue(service.canPushAndIncrement("u3", 1));
        // 人为塞入过期阻塞
        var field = ImPushBackPressureService.class.getDeclaredField("blockedUsers");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var map = (java.util.concurrent.ConcurrentHashMap<String, Long>) field.get(service);
        map.put("stale", System.currentTimeMillis() - 10 * 60_000L);
        map.put("fresh", System.currentTimeMillis());
        service.cleanupStaleBlocks(5 * 60_000L);
        assertFalse(map.containsKey("stale"));
        assertTrue(map.containsKey("fresh"));
    }

    @Test
    void rejectCountIncrementsOnAbortPolicy() {
        assertEquals(0, ImThreadPoolConfig.getRejectedCount());
        var handler = ImThreadPoolConfig.rejectAndAbort("test-pool");
        var executor = new java.util.concurrent.ThreadPoolExecutor(
                1, 1, 1, java.util.concurrent.TimeUnit.SECONDS,
                new java.util.concurrent.ArrayBlockingQueue<>(1));
        executor.execute(() -> {});
        executor.execute(() -> {
            try {
                Thread.sleep(200);
            } catch (InterruptedException ignored) {
            }
        });
        assertThrows(java.util.concurrent.RejectedExecutionException.class, () ->
                handler.rejectedExecution(() -> {}, executor));
        assertTrue(ImThreadPoolConfig.getRejectedCount() >= 1);
        executor.shutdownNow();
    }
}
