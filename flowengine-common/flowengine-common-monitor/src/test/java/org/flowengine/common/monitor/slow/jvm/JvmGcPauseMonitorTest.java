package org.flowengine.common.monitor.slow.jvm;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 20261219-chenweihua：验证 GC 停顿阈值判定——低于阈值不入队/不落库，达到或超过阈值才入队。
 */
@Tag("dev")
class JvmGcPauseMonitorTest {

    @Test
    void belowThresholdShouldNotEnqueueOrPersist() {
        JvmPauseWriter writer = mock(JvmPauseWriter.class);
        JvmPauseProperties properties = new JvmPauseProperties();
        properties.setPauseThresholdMs(1000L);
        JvmGcPauseMonitor monitor = new JvmGcPauseMonitor(writer, properties, false);

        monitor.handleGc("G1 Young Generation", "Metadata GC Threshold",
                999L, 100L, 50L, LocalDateTime.of(2026, 12, 19, 10, 0, 0));

        verifyNoInteractions(writer);
    }

    @Test
    void aboveThresholdShouldEnqueueRecord() {
        JvmPauseWriter writer = mock(JvmPauseWriter.class);
        JvmPauseProperties properties = new JvmPauseProperties();
        properties.setPauseThresholdMs(1000L);
        JvmGcPauseMonitor monitor = new JvmGcPauseMonitor(writer, properties, false);
        LocalDateTime when = LocalDateTime.of(2026, 12, 19, 10, 0, 0);

        monitor.handleGc("G1 Old Generation", "G1 Evacuation Pause",
                3000L, 2048L, 512L, when);

        ArgumentCaptor<JvmPauseRecord> captor = ArgumentCaptor.forClass(JvmPauseRecord.class);
        verify(writer).enqueue(captor.capture());
        JvmPauseRecord record = captor.getValue();
        assertEquals("G1 Old Generation", record.getGcName());
        assertEquals("G1 Evacuation Pause", record.getGcCause());
        assertEquals(3000L, record.getPauseMs());
        assertEquals(2048L, record.getHeapBeforeMb());
        assertEquals(512L, record.getHeapAfterMb());
        assertEquals(when, record.getCreateTime());
    }

    @Test
    void disabledMonitorShouldNotEnqueue() {
        JvmPauseWriter writer = mock(JvmPauseWriter.class);
        JvmPauseProperties properties = new JvmPauseProperties();
        properties.setEnabled(false);
        JvmGcPauseMonitor monitor = new JvmGcPauseMonitor(writer, properties, false);

        monitor.handleGc("G1 Old Generation", "G1 Evacuation Pause",
                5000L, 2048L, 512L, LocalDateTime.now());

        verifyNoInteractions(writer);
    }
}
