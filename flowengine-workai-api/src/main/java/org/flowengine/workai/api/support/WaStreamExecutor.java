package org.flowengine.workai.api.support;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 流式对话专用线程池。
 *
 * <p>为什么能用「线程池核心线程数」直接当并发上限：模型调用是阻塞 IO（等上游吐流），
 * 一个请求占一个线程直到结束，所以池大小就是并发数；队列只吸收短时突发，
 * 队满时立刻拒绝并回明确的 AI_BUSY，而不是让请求在 Tomcat 线程里无限排队。
 *
 * <p>不共用在线上其它业务的线程池：模型调用最长可达 2 分钟，
 * 混进公共池会把不相关的接口一起拖慢。
 */
@Slf4j
@Component
public class WaStreamExecutor {

    private final ThreadPoolExecutor pool;

    public WaStreamExecutor(
            @Value("${flowengine.workai.global-max-concurrency:8}") int maxConcurrency,
            @Value("${flowengine.workai.queue-capacity:64}") int queueCapacity) {
        int core = Math.max(1, maxConcurrency);
        int capacity = Math.max(1, queueCapacity);
        AtomicInteger counter = new AtomicInteger(1);
        ThreadFactory factory = task -> {
            Thread thread = new Thread(task, "WorkAi-stream-" + counter.getAndIncrement());
            // 守护线程：应用停止时不必等模型调用跑完，避免优雅停机的等待窗口被拉长
            thread.setDaemon(true);
            return thread;
        };
        this.pool = new ThreadPoolExecutor(core, core, 60L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(capacity), factory, new ThreadPoolExecutor.AbortPolicy());
        log.info("[WorkAi] 流式对话线程池就绪：并发={}，队列={}", core, capacity);
    }

    /** 提交任务；池与队列都满时抛 {@link RejectedExecutionException}，由调用方翻译成 AI_BUSY */
    public void submit(Runnable task) throws RejectedExecutionException {
        pool.execute(task);
    }

    @PreDestroy
    public void shutdown() {
        pool.shutdownNow();
    }
}
