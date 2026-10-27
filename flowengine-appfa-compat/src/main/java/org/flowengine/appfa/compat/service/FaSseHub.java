package org.flowengine.appfa.compat.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 20261027-chenweihua-appfa SSE 消息推送中枢（自 srjeeping TransportController 的内存连接表迁移）。
 * 单实例内存态即可：appfa 轮询/长轮询/SSE 三通道共用同一注册表，消息入库后按 sessionId 推送。
 * 容量与超时对齐旧实现（最大 1000 连接、3 小时超时、15s 心跳——appfa SSETransport 心跳超时阈值 35s）。
 */
@Slf4j
@Service
public class FaSseHub {

    private static final int MAX_CONNECTIONS = 1000;
    private static final long SSE_TIMEOUT_MS = 3 * 60 * 60 * 1000L;

    /** sessionId(=userId) → emitter；同端重连后者顶掉前者 */
    private final Map<String, SseEmitter> emitters = new ConcurrentHashMap<>();
    private final ScheduledExecutorService heartbeat =
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "fa-sse-heartbeat");
            t.setDaemon(true);
            return t;
        });

    public FaSseHub() {
        heartbeat.scheduleAtFixedRate(this::sendHeartbeat, 15, 15, TimeUnit.SECONDS);
    }

    public SseEmitter connect(String sessionId) {
        if (emitters.size() >= MAX_CONNECTIONS && !emitters.containsKey(sessionId)) {
            throw new IllegalStateException("SSE连接数已达上限");
        }
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        SseEmitter old = emitters.put(sessionId, emitter);
        if (old != null) {
            try {
                old.complete();
            } catch (Exception ignored) {
                // 旧连接收尾失败不影响顶替
            }
        }
        emitter.onCompletion(() -> emitters.remove(sessionId, emitter));
        emitter.onTimeout(() -> emitters.remove(sessionId, emitter));
        emitter.onError(e -> emitters.remove(sessionId, emitter));
        try {
            // appfa SSETransport 对 type==='connected' 只刷新心跳不派发，首帧用它确认建连
            emitter.send(SseEmitter.event().name("message").data(
                "{\"type\":\"connected\",\"sessionId\":\"" + sessionId + "\"}"));
        } catch (IOException e) {
            emitters.remove(sessionId, emitter);
        }
        return emitter;
    }

    /** 向指定会话推送 JSON 文本；无连接静默跳过（轮询通道兜底） */
    public void push(String sessionId, String json) {
        SseEmitter emitter = emitters.get(sessionId);
        if (emitter == null) {
            return;
        }
        try {
            emitter.send(SseEmitter.event().name("message").data(json));
        } catch (Exception e) {
            emitters.remove(sessionId, emitter);
            log.debug("[FaSseHub] 推送失败移除连接 sessionId={}: {}", sessionId, e.getMessage());
        }
    }

    public boolean isOnline(String sessionId) {
        return emitters.containsKey(sessionId);
    }

    private void sendHeartbeat() {
        emitters.forEach((sid, emitter) -> {
            try {
                emitter.send(SseEmitter.event().name("message")
                    .data("{\"type\":\"heartbeat\",\"time\":" + System.currentTimeMillis() + "}"));
            } catch (Exception e) {
                emitters.remove(sid, emitter);
            }
        });
    }
}
