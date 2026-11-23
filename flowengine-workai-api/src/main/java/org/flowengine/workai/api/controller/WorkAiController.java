package org.flowengine.workai.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.workai.api.dto.WaChatStreamRequest;
import org.flowengine.workai.api.support.WaStreamExecutor;
import org.flowengine.workai.application.cmd.WaChatCommand;
import org.flowengine.workai.application.dto.WaModelView;
import org.flowengine.workai.application.service.WorkAiChatService;
import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.domain.model.WaChatMessage;
import org.flowengine.workai.domain.model.WaChatRole;
import org.flowengine.workai.domain.model.WaUsage;
import org.flowengine.workai.domain.port.WaStreamListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * WorkAi 对话接口。
 *
 * <p>只做协议翻译：REST 取模型目录、POST-SSE 推流。业务判断全在应用层，
 * 这样同一套对话能力将来可以被「智能任务执行器」直接复用，不用绕过 HTTP。
 *
 * <p><b>为什么模型选择在前端而不是后端强制</b>：同一个端点往往挂多个模型
 * （qwen3.8-flash / qwen3.8-max / glm-5.3 …），选哪个属于用户偏好；
 * 后端只做白名单校验（不认识的模型名直接拒），避免前端传来一个任意字符串就打到上游。
 */
@Slf4j
@RestController
@RequestMapping("/workai")
@RequiredArgsConstructor
public class WorkAiController {

    private final WorkAiChatService chatService;
    private final WaStreamExecutor streamExecutor;

    @Value("${flowengine.workai.request-timeout-ms:320000}")
    private long streamTimeoutMs = 320_000L;

    /** 可用模型列表；未配置时返回空数组，前端据此提示「请联系管理员配置模型」 */
    @SaCheckLogin
    @GetMapping("/models")
    public R<List<WaModelView>> models() {
        return R.ok(chatService.listModels());
    }

    /**
     * 流式对话（SSE）。
     *
     * <p>事件序列：{@code meta} → 若干 {@code delta}/{@code reasoning} → {@code usage} → {@code done}；
     * 任何失败都发一个 {@code error} 事件后正常关流，而不是让浏览器看到 500 ——
     * fetch 一旦拿到非 2xx 就拿不到流里的错误码，前端只能显示「请求失败」。
     */
    @SaCheckLogin
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestBody WaChatStreamRequest body, HttpServletResponse response) {
        // 反向代理（Nginx）默认缓冲响应，会让逐字输出变成「憋一大段一次性吐出」
        response.setHeader("X-Accel-Buffering", "no");
        response.setHeader("Cache-Control", "no-cache");

        SseEmitter emitter = new SseEmitter(streamTimeoutMs);
        AtomicBoolean cancelled = new AtomicBoolean(false);
        AtomicBoolean completedNormally = new AtomicBoolean(false);

        // 浏览器断开 / 超时 / 报错都走这里：把 cancelled 置位，上游读流循环会尽快停
        emitter.onCompletion(() -> {
            if (!completedNormally.get()) {
                cancelled.set(true);
            }
        });
        emitter.onTimeout(() -> {
            cancelled.set(true);
            emitter.complete();
        });
        emitter.onError(error -> {
            cancelled.set(true);
            log.debug("[WorkAi] SSE 通道异常: {}", error == null ? "unknown" : error.getMessage());
        });

        WaChatCommand command = toCommand(body);
        String conversationId = body.getConversationId();
        try {
            streamExecutor.submit(() -> {
                try {
                    send(emitter, "meta", metaPayload(conversationId, body));
                    chatService.chatStream(command, new EmitterStreamListener(emitter, cancelled));
                    completedNormally.set(true);
                    emitter.complete();
                } catch (WaChatException e) {
                    sendError(emitter, e.code(), e.getMessage());
                    completedNormally.set(true);
                    emitter.complete();
                } catch (Exception e) {
                    log.warn("[WorkAi] 对话失败: {}", e.getMessage());
                    sendError(emitter, WaErrorCode.AI_INTERNAL_ERROR, "对话失败，请稍后重试");
                    completedNormally.set(true);
                    emitter.complete();
                }
            });
        } catch (RejectedExecutionException e) {
            log.warn("[WorkAi] 并发与队列已满，拒绝请求");
            sendError(emitter, WaErrorCode.AI_BUSY, "AI 服务繁忙，请稍后重试");
            completedNormally.set(true);
            emitter.complete();
        }
        return emitter;
    }

    private WaChatCommand toCommand(WaChatStreamRequest body) {
        List<WaChatMessage> history = new ArrayList<>();
        if (body.getHistory() != null) {
            for (WaChatStreamRequest.HistoryMessage item : body.getHistory()) {
                if (item == null || item.getContent() == null || item.getContent().isBlank()) {
                    continue;
                }
                history.add(new WaChatMessage(WaChatRole.from(item.getRole()), item.getContent()));
            }
        }
        return new WaChatCommand(body.getProviderKey(), body.getModelKey(), body.getContent(), history,
                body.getSkillLabel());
    }

    private Map<String, Object> metaPayload(String conversationId, WaChatStreamRequest body) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("conversationId", conversationId == null ? "" : conversationId);
        meta.put("providerKey", body.getProviderKey() == null ? "" : body.getProviderKey());
        meta.put("modelKey", body.getModelKey() == null ? "" : body.getModelKey());
        meta.put("requestId", java.util.UUID.randomUUID().toString());
        return meta;
    }

    private void sendError(SseEmitter emitter, WaErrorCode code, String message) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("code", code.name());
        payload.put("message", message == null ? "对话失败" : message);
        payload.put("retryable", code == WaErrorCode.AI_BUSY || code == WaErrorCode.AI_TIMEOUT
                || code == WaErrorCode.AI_UPSTREAM_ERROR);
        try {
            send(emitter, "error", payload);
        } catch (Exception ignored) {
            // 通道已关闭，错误无处可送；调用方已断开，不需要再处理
        }
    }

    private void send(SseEmitter emitter, String event, Object data) throws IOException {
        emitter.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
    }

    /**
     * 把领域回调翻译成 SSE 事件。
     *
     * <p>{@code cancelled()} 直接读控制器的原子标志：上游适配器逐帧检查它，
     * 用户点「停止生成」或关页面后，模型推理不会继续空转。
     */
    private final class EmitterStreamListener implements WaStreamListener {

        private final SseEmitter emitter;
        private final AtomicBoolean cancelled;

        private EmitterStreamListener(SseEmitter emitter, AtomicBoolean cancelled) {
            this.emitter = emitter;
            this.cancelled = cancelled;
        }

        @Override
        public void onDelta(String text) {
            try {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("text", text);
                send(emitter, "delta", payload);
            } catch (IOException e) {
                // 写不出去说明浏览器已断开，置位让上游停止读流
                cancelled.set(true);
                throw WaChatException.aborted();
            }
        }

        @Override
        public void onReasoning(String text) {
            try {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("text", text);
                send(emitter, "reasoning", payload);
            } catch (IOException e) {
                cancelled.set(true);
                throw WaChatException.aborted();
            }
        }

        @Override
        public void onUsage(WaUsage usage) {
            try {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("promptTokens", usage.promptTokens());
                payload.put("completionTokens", usage.completionTokens());
                payload.put("totalTokens", usage.totalTokens());
                payload.put("known", usage.isKnown());
                send(emitter, "usage", payload);
            } catch (IOException e) {
                log.debug("[WorkAi] usage 事件发送失败（通道可能已关闭）");
            }
        }

        @Override
        public void onDone(String finishReason) {
            try {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("finishReason", finishReason == null ? "" : finishReason);
                send(emitter, "done", payload);
            } catch (IOException e) {
                log.debug("[WorkAi] done 事件发送失败（通道可能已关闭）");
            }
        }

        @Override
        public boolean cancelled() {
            return cancelled.get();
        }
    }
}
