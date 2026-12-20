package org.flowengine.asset.domain.service;

import org.flowengine.asset.domain.model.entity.CodeSegment;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("dev")
class CodeRuleEngineTest {

    @Test
    void previewUsesStartValueAndNeverTouchesSequenceTable() {
        String code = CodeRuleEngine.preview(null, "IT", "HQ", "3F", LocalDate.of(2026, 12, 19));
        assertEquals("202612-000001", code);
        // 再预览一次仍是同一个值：预览没有推进任何状态
        assertEquals(code, CodeRuleEngine.preview(null, "IT", "HQ", "3F", LocalDate.of(2026, 12, 19)));
    }

    @Test
    void segmentTypesAndWidthAreValidated() {
        assertThrows(ServiceException.class,
                () -> CodeRuleEngine.parse("[{\"type\":\"unknown\"}]"));
        assertThrows(ServiceException.class,
                () -> CodeRuleEngine.parse("[{\"type\":\"seq\",\"width\":19}]"));
        assertTrue(CodeRuleEngine.parse(null).size() >= 3);
    }

    // 20261219-chenweihua：本测试只验证纯渲染函数 render 的线程安全，
    // 不验证数据库出号；AtomicLong 仅作为渲染入参，不代表真实号段预占。
    // 数据库并发出号（UPDATE 冲突 → ON CONFLICT 补插 → 重试）见 CodeSeqConcurrentIntegrationTest。
    @Test
    void concurrentRenderingOfPureFunctionProducesNoDuplicate() throws Exception {
        List<CodeSegment> segments = CodeRuleEngine.parse(CodeRuleEngine.DEFAULT_SEGMENTS);
        AtomicLong sequence = new AtomicLong(1);
        Set<String> codes = ConcurrentHashMap.newKeySet();
        int tasks = 100;
        CountDownLatch ready = new CountDownLatch(tasks);
        CountDownLatch start = new CountDownLatch(1);
        // 线程池必须不小于任务数：每个任务在 start.await() 处阻塞，若线程数不足，
        // 未获得线程的任务无法 countDown，ready 永远归不了零导致栅栏死锁。
        ExecutorService pool = Executors.newFixedThreadPool(tasks);
        List<java.util.concurrent.Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < tasks; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    long value = sequence.getAndIncrement();
                    codes.add(CodeRuleEngine.render(segments, "IT", "HQ", "3F", value, LocalDate.of(2026, 12, 19)));
                    return null;
                }));
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            for (java.util.concurrent.Future<?> future : futures) {
                future.get(5, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(tasks, codes.size());
    }

    @Test
    void scopeKeyChangesWithResetDimension() {
        List<CodeSegment> global = List.of(segment("seq", "global", 6, 1));
        List<CodeSegment> byCategory = List.of(segment("seq", "category", 6, 1));
        assertEquals("42", CodeRuleEngine.scopeKey(42L, global, "IT", "HQ", "3F", LocalDate.of(2026, 12, 19)));
        assertEquals("42|IT", CodeRuleEngine.scopeKey(42L, byCategory, "IT", "HQ", "3F", LocalDate.of(2026, 12, 19)));
    }

    private static CodeSegment segment(String type, String resetScope, int width, int start) {
        CodeSegment segment = new CodeSegment();
        segment.setType(type);
        segment.setResetScope(resetScope);
        segment.setWidth(width);
        segment.setStart(start);
        return segment;
    }
}
