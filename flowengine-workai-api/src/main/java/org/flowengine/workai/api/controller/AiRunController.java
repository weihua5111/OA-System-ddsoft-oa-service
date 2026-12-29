package org.flowengine.workai.api.controller;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.api.support.AiContexts;
import org.flowengine.workai.application.service.AiRunAppService;
import org.flowengine.workai.application.support.AiContext;
import org.flowengine.workai.domain.model.ai.AiRunModels.AgentRun;
import org.flowengine.workai.domain.model.ai.AiRunModels.RunEvent;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import cn.dev33.satoken.annotation.SaCheckLogin;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Agent Runtime 端点（规范 §8.2，固定路径，与既有 /workai/assistant/chat/** 并存）：
 * POST /runs、GET /runs/{runId}、GET /runs/{runId}/events（SSE）、POST /runs/{runId}/confirm、POST /runs/{runId}/cancel。
 * 审批复用 /workai/my/approvals 与 /workai/admin/approvals（由 AiApprovalAppService 桥接），不新建第二套审批。
 */
@RestController
@RequestMapping("/workai/assistant")
@RequiredArgsConstructor
public class AiRunController {

    private static final AtomicInteger SSE_SEQ = new AtomicInteger();

    private final AiRunAppService runService;

    /** SSE 轮询线程池：长连接各自占线程直到终态/断开，与对话流式线程池隔离，避免互相饿死 */
    private final ExecutorService sseExecutor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "ai-run-sse-" + SSE_SEQ.incrementAndGet());
        t.setDaemon(true);
        return t;
    });

    @PreDestroy
    public void shutdown() {
        sseExecutor.shutdownNow();
    }

    @SaCheckLogin
    @PostMapping("/runs")
    public R<Map<String, Object>> create(@RequestBody(required = false) Map<String, Object> body) {
        return R.ok(runService.create(AiContexts.current(), body));
    }

    @SaCheckLogin
    @GetMapping("/runs/{runId}")
    public R<Map<String, Object>> get(@PathVariable String runId) {
        return R.ok(runService.getRun(AiContexts.current(), runId));
    }

    @SaCheckLogin
    @PostMapping("/runs/{runId}/confirm")
    public R<Map<String, Object>> confirm(@PathVariable String runId,
                                          @RequestBody(required = false) Map<String, Object> body) {
        return R.ok(runService.confirm(AiContexts.current(), runId, body));
    }

    @SaCheckLogin
    @PostMapping("/runs/{runId}/cancel")
    public R<Map<String, Object>> cancel(@PathVariable String runId,
                                         @RequestBody(required = false) Map<String, Object> body) {
        return R.ok(runService.cancel(AiContexts.current(), runId, body));
    }

    /**
     * POST /workai/assistant/runs/{runId}/retry（PLAN §1.1.6）：
     * 仅 failed 运行可重试，复用落盘计划从失败步重新执行；非 failed/重复重试返回 409 AI_RUN_NOT_RETRYABLE。
     */
    @SaCheckLogin
    @PostMapping("/runs/{runId}/retry")
    public R<Map<String, Object>> retry(@PathVariable String runId,
                                         @RequestBody(required = false) Map<String, Object> body) {
        return R.ok(runService.retry(AiContexts.current(), runId, body));
    }

    /**
     * SSE 事件流：每帧 id/event/data；Last-Event-ID（或 lastEventId 参数）之后重放；
     * 无新事件时按流间隔发送心跳注释（默认 15s，flowengine.workai.run.sse-heartbeat-ms 可配）；
     * 事件持久化于 fe_ai_run_event，断线/重启后凭 Last-Event-ID 续传。
     */
    @SaCheckLogin
    @GetMapping(value = "/runs/{runId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@PathVariable String runId,
                             @RequestHeader(value = "Last-Event-ID", required = false) String lastEventIdHeader,
                             @RequestParam(value = "lastEventId", required = false) String lastEventIdParam,
                             HttpServletResponse response) {
        // 必须显式覆写 Content-Type：全局 SaInterceptor 会在控制器执行前预设 application/json，
        // 而 SseEmitter 只在 Content-Type 为 null 时才补 text/event-stream；不覆写会以 JSON 类型发 SSE 流，
        // 浏览器 EventSource 会直接拒收（与 IndRealtimeStreamController 同一处理）。
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Connection", "keep-alive");
        AiContext ctx = AiContexts.current();
        runService.streamRun(ctx, runId);
        int lastSeq = parseLastSeq(lastEventIdHeader, lastEventIdParam);
        long heartbeatMs = Math.max(1000L, runService.sseHeartbeatMs());
        SseEmitter emitter = new SseEmitter(0L);
        AtomicBoolean stop = new AtomicBoolean(false);
        emitter.onCompletion(() -> stop.set(true));
        emitter.onTimeout(() -> {
            stop.set(true);
            emitter.complete();
        });
        emitter.onError(e -> stop.set(true));
        try {
            sseExecutor.execute(() -> pump(emitter, stop, ctx, runId, lastSeq, heartbeatMs));
        } catch (RejectedExecutionException e) {
            throw new ServiceException("[AI_RUN_CONFLICT] SSE 连接过多，请稍后重试", 429);
        }
        return emitter;
    }

    private void pump(SseEmitter emitter, AtomicBoolean stop, AiContext ctx, String runId, int lastSeq,
                      long heartbeatMs) {
        int cursor = lastSeq;
        long lastWrite = System.currentTimeMillis();
        try {
            while (!stop.get()) {
                List<RunEvent> events = runService.eventsAfter(ctx, runId, cursor);
                for (RunEvent e : events) {
                    emitter.send(SseEmitter.event().id(String.valueOf(e.seq())).name("message")
                            .data(e.payloadJson(), MediaType.TEXT_PLAIN));
                    cursor = e.seq();
                    lastWrite = System.currentTimeMillis();
                }
                AgentRun run = runService.streamRun(ctx, runId);
                boolean terminal = run != null && isTerminal(run.getStatus());
                int nextSeq = run == null ? cursor : run.getNextSeq();
                if (terminal && cursor >= nextSeq) {
                    stop.set(true);
                    emitter.complete();
                    break;
                }
                if (events.isEmpty()) {
                    long now = System.currentTimeMillis();
                    if (now - lastWrite >= heartbeatMs) {
                        emitter.send(SseEmitter.event().comment(" ping"));
                        lastWrite = now;
                    }
                    try {
                        Thread.sleep(150L);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
                if (stop.get()) {
                    break;
                }
            }
        } catch (IOException | RuntimeException e) {
            stop.set(true);
            try {
                emitter.completeWithError(e);
            } catch (Exception ignore) {
                // 客户端已断开
            }
        }
    }

    private static boolean isTerminal(String status) {
        return "completed".equals(status) || "failed".equals(status) || "cancelled".equals(status);
    }

    private static int parseLastSeq(String header, String param) {
        String raw = header != null && !header.isBlank() ? header : param;
        if (raw == null || raw.isBlank()) {
            return 0;
        }
        try {
            int v = Integer.parseInt(raw.trim());
            return Math.max(0, v);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
