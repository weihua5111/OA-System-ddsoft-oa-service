package org.flowengine.workai.api.support;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.application.support.AiChatSink;
import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.model.WaUsage;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * AI 流式接口统一 SSE 通道：meta / delta / reasoning / tool / approval / usage / done / error。
 * 业务异常也在流内以 error 事件返回，前端 fetch 始终能读到可展示的错误文案。
 */
@Slf4j
public final class AiSseSupport {

    public static final long DEFAULT_TIMEOUT_MS = 320_000L;

    private AiSseSupport() {
    }

    public static SseEmitter start(HttpServletResponse response, WaStreamExecutor executor, long timeoutMs,
                                   Consumer<AiChatSink> work) {
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-cache");
        SseEmitter emitter = new SseEmitter(timeoutMs);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        AtomicBoolean completedNormally = new AtomicBoolean(false);
        emitter.onCompletion(() -> {
            if (!completedNormally.get()) {
                cancelled.set(true);
            }
        });
        emitter.onTimeout(() -> {
            cancelled.set(true);
            emitter.complete();
        });
        emitter.onError(e -> cancelled.set(true));
        EmitterSink sink = new EmitterSink(emitter, cancelled);
        try {
            executor.submit(() -> {
                try {
                    work.accept(sink);
                    completedNormally.set(true);
                    emitter.complete();
                } catch (WaChatException e) {
                    sink.sendError(e.code().name(), e.getMessage(), false);
                    completedNormally.set(true);
                    emitter.complete();
                } catch (ServiceException e) {
                    sink.sendError("AI_INVALID_REQUEST", e.getMessage(), false);
                    completedNormally.set(true);
                    emitter.complete();
                } catch (Exception e) {
                    log.warn("[WorkAi] AI 流式处理异常: {}", e.getMessage());
                    sink.sendError("AI_INTERNAL_ERROR", "服务处理失败，请稍后重试", true);
                    completedNormally.set(true);
                    emitter.complete();
                }
            });
        } catch (RejectedExecutionException e) {
            log.warn("[WorkAi] AI 并发与队列已满，拒绝请求");
            sink.sendError("AI_BUSY", "AI 服务繁忙，请稍后重试", true);
            completedNormally.set(true);
            emitter.complete();
        }
        return emitter;
    }

    /** 把流事件翻译成 SSE 帧；写失败即视为客户端断开并取消上游生成 */
    private static final class EmitterSink implements AiChatSink {
        private final SseEmitter emitter;
        private final AtomicBoolean cancelled;

        private EmitterSink(SseEmitter emitter, AtomicBoolean cancelled) {
            this.emitter = emitter;
            this.cancelled = cancelled;
        }

        @Override
        public void onMeta(Map<String, Object> meta) {
            emit("meta", meta);
        }

        @Override
        public void onTool(Map<String, Object> event) {
            emit("tool", event);
        }

        @Override
        public void onCitation(List<Map<String, Object>> items) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("items", items == null ? List.of() : items);
            emit("citation", p);
        }

        @Override
        public void onApproval(Map<String, Object> approval) {
            emit("approval", approval);
        }

        @Override
        public void onDelta(String text) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("text", text);
            try {
                send("delta", p);
            } catch (IOException e) {
                cancelled.set(true);
                throw WaChatException.aborted();
            }
        }

        @Override
        public void onReasoning(String text) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("text", text);
            try {
                send("reasoning", p);
            } catch (IOException e) {
                cancelled.set(true);
                throw WaChatException.aborted();
            }
        }

        @Override
        public void onUsage(WaUsage usage) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("promptTokens", usage.promptTokens());
            p.put("completionTokens", usage.completionTokens());
            p.put("totalTokens", usage.totalTokens());
            p.put("known", usage.isKnown());
            emit("usage", p);
        }

        @Override
        public void onDone(String finishReason) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("finishReason", finishReason == null ? "" : finishReason);
            emit("done", p);
        }

        @Override
        public void onError(String code, String message) {
            sendError(code, message, false);
        }

        @Override
        public boolean cancelled() {
            return cancelled.get();
        }

        void sendError(String code, String message, boolean retryable) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("code", code == null ? "AI_INTERNAL_ERROR" : code);
            p.put("message", message == null ? "AI 服务处理失败" : message);
            p.put("retryable", retryable);
            emit("error", p);
        }

        private void emit(String event, Object payload) {
            try {
                send(event, payload);
            } catch (IOException e) {
                cancelled.set(true);
            }
        }

        private void send(String event, Object payload) throws IOException {
            emitter.send(SseEmitter.event().name(event).data(payload, MediaType.APPLICATION_JSON));
        }
    }
}