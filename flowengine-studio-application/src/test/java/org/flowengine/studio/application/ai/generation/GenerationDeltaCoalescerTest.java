package org.flowengine.studio.application.ai.generation;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261228-AI16：流式增量合并器单测（小分片合并为单帧、超阈值分帧、尾缓冲 flush、空分片忽略）。
 */
@Tag("local")
class GenerationDeltaCoalescerTest {

    @Test
    void smallFragmentsAreBufferedUntilFlushAsSingleEvent() {
        List<String> events = new ArrayList<>();
        GenerationDeltaCoalescer coalescer = new GenerationDeltaCoalescer(events::add);

        coalescer.accept("{\"nodes\":");
        coalescer.accept(null);
        coalescer.accept("");
        coalescer.accept("[{\"type\":\"text\"}]}");
        assertTrue(events.isEmpty(), "累计未达阈值且时间窗内不下发");
        assertEquals(2, coalescer.acceptedFragments());

        coalescer.flush();
        assertEquals(List.of("{\"nodes\":[{\"type\":\"text\"}]}"), events);
        assertEquals(1, coalescer.emittedEvents());

        coalescer.flush();
        assertEquals(1, events.size(), "空缓冲 flush 不产生重复事件");
    }

    @Test
    void bufferAboveThresholdFlushesWithoutLosingOrReorderingText() {
        List<String> events = new ArrayList<>();
        GenerationDeltaCoalescer coalescer = new GenerationDeltaCoalescer(events::add);
        String unit = "0123456789";
        StringBuilder expected = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            coalescer.accept(unit);
            expected.append(unit);
        }
        coalescer.flush();

        String joined = String.join("", events);
        assertEquals(expected.toString(), joined);
        assertTrue(events.size() >= 4, "360 字符应至少按 180 字符阈值分 2 帧（由时间窗决定上限）");
        assertEquals(60, coalescer.acceptedFragments());
        assertEquals(events.size(), coalescer.emittedEvents());
        for (String event : events) {
            assertTrue(event.length() <= GenerationDeltaCoalescer.MAX_BUFFER_CHARS + 10,
                    "单帧不应无界膨胀: " + event.length());
        }
    }
}
