package org.flowengine.common.monitor.slow;

import org.flowengine.common.mybatis.slow.SqlTrace;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261219-chenweihua：跨线程归属的行为锁定。
 *
 * <p>锁定的事实：
 * <ul>
 *   <li>{@code wrap} 后的任务在别的线程执行时能拿到发起线程的 Holder，结束后线程恢复原状；</li>
 *   <li>别的线程上执行的 SQL 计入发起请求的 sqlCount / sqlTotalMs（这正是修复前的缺陷）；</li>
 *   <li>多线程并发 accept 同一个 Holder 不丢条数；</li>
 *   <li>{@code adopt(null)} 等价于 close。</li>
 * </ul>
 */
@Tag("local")
class SlowLogContextPropagationTest {

    private final SlowLogProperties properties = new SlowLogProperties();

    @AfterEach
    void tearDown() {
        SlowLogContext.close();
    }

    private static SqlTrace trace(long durationMs) {
        return new SqlTrace(null, null, durationMs, -1L, null);
    }

    @Test
    void 别的线程执行的任务能拿到发起请求的Holder() throws Exception {
        SlowLogContext.open("/a", "GET", "1.1.1.1", "t-1", 9L, "张三", System.nanoTime());
        SlowLogContext.Holder holder = SlowLogContext.peek();

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            List<SlowLogContext.Holder> seen = new ArrayList<>();
            Future<?> future = pool.submit(SlowLogContext.wrap((Runnable) () -> seen.add(SlowLogContext.peek())));
            future.get(5, TimeUnit.SECONDS);

            assertEquals(1, seen.size());
            assertSame(holder, seen.get(0));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void 别的线程上执行的SQL计入发起请求的统计() throws Exception {
        SlowLogContext.open("/a", "GET", "1.1.1.1", "t-2", 9L, "张三", System.nanoTime());
        SlowLogContext.Holder holder = SlowLogContext.peek();

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            // 修复前：异步线程 peek() 为 null，这条 SQL 会被落成「无接口的独立慢 SQL」或直接消失
            Future<?> future = pool.submit(SlowLogContext.wrap((Runnable) () -> {
                SlowLogContext.Holder current = SlowLogContext.peek();
                current.accept(trace(120L), properties);
                current.accept(trace(80L), properties);
            }));
            future.get(5, TimeUnit.SECONDS);

            assertEquals(2, holder.sqlCount());
            assertEquals(200L, holder.sqlTotalMs());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void 任务结束后线程不残留上下文() throws Exception {
        SlowLogContext.open("/a", "GET", "1.1.1.1", "t-3", 9L, "张三", System.nanoTime());

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            pool.submit(SlowLogContext.wrap((Runnable) () -> { })).get(5, TimeUnit.SECONDS);
            // 同一线程再跑一个未包装的任务，必须看不到上一个请求的 Holder
            Future<SlowLogContext.Holder> next = pool.submit(SlowLogContext::peek);
            assertNull(next.get(5, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void wrap的Callable同样归属且返回原值() throws Exception {
        SlowLogContext.open("/a", "GET", "1.1.1.1", "t-4", 9L, "张三", System.nanoTime());
        SlowLogContext.Holder holder = SlowLogContext.peek();

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Integer> future = pool.submit(SlowLogContext.wrap(() -> {
                SlowLogContext.peek().accept(trace(30L), properties);
                return 42;
            }));
            assertEquals(42, future.get(5, TimeUnit.SECONDS));
            assertEquals(1, holder.sqlCount());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void adoptNull等价于close() {
        SlowLogContext.open("/a", "GET", "1.1.1.1", "t-5", 9L, "张三", System.nanoTime());
        assertTrue(SlowLogContext.peek() != null);

        SlowLogContext.adopt(null);
        assertNull(SlowLogContext.peek());
    }

    @Test
    void 并发accept同一个Holder不丢条数() throws Exception {
        SlowLogContext.open("/a", "GET", "1.1.1.1", "t-6", 9L, "张三", System.nanoTime());
        SlowLogContext.Holder holder = SlowLogContext.peek();

        int threads = 8;
        int perThread = 200;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(SlowLogContext.wrap((Runnable) () -> {
                    try {
                        start.await(5, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    for (int j = 0; j < perThread; j++) {
                        SlowLogContext.peek().accept(trace(1L), properties);
                    }
                })));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(20, TimeUnit.SECONDS);
            }

            assertEquals(threads * perThread, holder.sqlCount());
            assertEquals(threads * perThread, holder.sqlTotalMs());
        } finally {
            pool.shutdownNow();
        }
    }
}
