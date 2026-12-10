package org.flowengine.common.idempotent;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 并发占位验证：同一个键被 N 个线程同时抢，必须只有 1 个赢。
 *
 * <p>这是幂等锁唯一的存在理由，用 mock 测不出来——mock 只能证明「我按我以为的方式调了
 * Redisson」，证明不了 Redisson 与 Redis 合起来是否原子。因此打真实 Redis。
 *
 * <p>连不上就 {@code assumeTrue} 跳过而不是断言成功：CI 上没有 Redis，
 * 让测试红会把人逼去删测试，让它假绿更糟。
 */
@Tag("dev")
@Tag("local")
class IdempotentSupportConcurrencyTest {

    private static RedissonClient redissonClient;
    private static IdempotentSupport support;

    /**
     * 凭据只从环境读，绝不写进源码或提交历史。
     * 本机跑法：先设 FLOWENGINE_TEST_REDIS_PASSWORD 再执行本测试；不设则自动跳过。
     */
    @BeforeAll
    static void connect() {
        String password = System.getenv("FLOWENGINE_TEST_REDIS_PASSWORD");
        String host = System.getenv().getOrDefault("FLOWENGINE_TEST_REDIS_HOST", "127.0.0.1");
        String port = System.getenv().getOrDefault("FLOWENGINE_TEST_REDIS_PORT", "6379");
        Assumptions.assumeTrue(password != null && !password.isBlank(),
                "未提供 FLOWENGINE_TEST_REDIS_PASSWORD，跳过并发占位验证");
        try {
            Config config = new Config();
            SingleServerConfig single = config.useSingleServer();
            single.setAddress("redis://" + host + ":" + port).setConnectionMinimumIdleSize(1);
            single.setPassword(password);
            // 探针键写在独立库，避免与开发库里的在途幂等键互相干扰
            single.setDatabase(Integer.parseInt(System.getenv().getOrDefault("FLOWENGINE_TEST_REDIS_DATABASE", "15")));
            redissonClient = Redisson.create(config);
            redissonClient.getBucket("flowengine:idempotency-probe:ping").set("1", Duration.ofSeconds(5));
            support = new RedissonIdempotentSupport(redissonClient);
        } catch (Throwable t) {
            Assumptions.abort("本机 Redis 不可用，跳过并发占位验证: " + t.getClass().getSimpleName());
        }
    }

    @AfterAll
    static void close() {
        if (redissonClient != null) {
            redissonClient.shutdown();
        }
    }

    @Test
    void concurrentAcquireAllowsExactlyOneWinner() throws Exception {
        int callers = 10;
        // 每次跑用唯一键，避免上一次运行残留的键把本轮全部判成重复
        String key = "flowengine:idempotency-probe:" + UUID.randomUUID();

        ExecutorService pool = Executors.newFixedThreadPool(callers);
        CountDownLatch ready = new CountDownLatch(callers);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger winners = new AtomicInteger();

        try {
            for (int i = 0; i < callers; i++) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        // 所有线程卡在同一个起跑线上，才叫并发而不是顺序执行
                        go.await(5, TimeUnit.SECONDS);
                        if (support.tryAcquire(key, Duration.ofSeconds(30), false)) {
                            winners.incrementAndGet();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS), "线程池未就绪");
            go.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS), "并发任务未在时限内完成");
        } finally {
            pool.shutdownNow();
            support.release(key);
        }

        assertEquals(1, winners.get(), "同一幂等键并发 " + callers + " 次只应放行 1 次");
    }

    @Test
    void releasedKeyCanBeAcquiredAgain() {
        String key = "flowengine:idempotency-probe:" + UUID.randomUUID();
        try {
            assertTrue(support.tryAcquire(key, Duration.ofSeconds(30), false));
            assertTrue(!support.tryAcquire(key, Duration.ofSeconds(30), false), "未释放前应判为重复");
            support.release(key);
            assertTrue(support.tryAcquire(key, Duration.ofSeconds(30), false), "释放后应允许重试");
        } finally {
            support.release(key);
        }
    }
}