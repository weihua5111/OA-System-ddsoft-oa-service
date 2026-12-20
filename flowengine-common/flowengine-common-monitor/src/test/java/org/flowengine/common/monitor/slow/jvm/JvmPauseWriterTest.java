package org.flowengine.common.monitor.slow.jvm;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261219-chenweihua：验证 GC 停顿异步落库器——正常落库与队列满丢弃不抛异常。
 */
@Tag("dev")
class JvmPauseWriterTest {

    @Test
    void enqueueShouldPersistRecord() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        JvmPauseProperties properties = new JvmPauseProperties();
        JvmPauseWriter writer = new JvmPauseWriter(jdbcTemplate, properties);
        try {
            LocalDateTime when = LocalDateTime.of(2026, 12, 19, 10, 0, 0);
            writer.enqueue(new JvmPauseRecord()
                    .setGcName("G1 Old Generation")
                    .setGcCause("G1 Evacuation Pause")
                    .setPauseMs(3000L)
                    .setHeapBeforeMb(2048L)
                    .setHeapAfterMb(512L)
                    .setCreateTime(when));

            verify(jdbcTemplate, timeout(2000).times(1)).update(
                    anyString(),
                    eq("G1 Old Generation"),
                    eq("G1 Evacuation Pause"),
                    eq(3000L),
                    eq(2048L),
                    eq(512L),
                    eq(Timestamp.valueOf(when)));
            assertEquals(0L, writer.getDroppedCount());
        } finally {
            writer.shutdown();
        }
    }

    @Test
    void queueFullShouldDropWithoutThrowing() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.update(anyString(), any(), any(), any(), any(), any(), any()))
                .thenAnswer(invocation -> {
                    started.countDown();
                    release.await(5, TimeUnit.SECONDS);
                    return 1;
                });

        JvmPauseProperties properties = new JvmPauseProperties();
        properties.setQueueCapacity(1);
        JvmPauseWriter writer = new JvmPauseWriter(jdbcTemplate, properties);
        try {
            JvmPauseRecord record = new JvmPauseRecord()
                    .setGcName("G1 Young Generation")
                    .setGcCause("G1 Evacuation Pause")
                    .setPauseMs(1500L)
                    .setHeapBeforeMb(100L)
                    .setHeapAfterMb(50L)
                    .setCreateTime(LocalDateTime.now());

            writer.enqueue(record); // 占住唯一消费线程
            assertTrue(started.await(2, TimeUnit.SECONDS), "消费者线程未在预期时间内开始落库");
            writer.enqueue(record); // 占住容量为 1 的队列
            writer.enqueue(record); // 队列已满：应丢弃
            writer.enqueue(record); // 队列已满：再丢弃

            assertEquals(2L, writer.getDroppedCount());
        } finally {
            release.countDown();
            writer.shutdown();
        }
    }
}
