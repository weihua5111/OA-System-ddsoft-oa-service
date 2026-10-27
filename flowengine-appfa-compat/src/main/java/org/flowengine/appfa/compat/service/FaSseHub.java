package org.flowengine.appfa.compat.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 20261027-chenweihua-appfa SSE 消息推送中枢（自 srjeeping TransportController 的内存连接表迁移）。
 * 单实例内存态即可：appfa 轮询/长轮询/SSE 三通道共用同一注册表，消息入库后按 sessionId 推送。
 * 容量与超时对齐旧实现（最大 1000 连接、3 小时超时、15s 心跳——appfa SSETransport 心跳超时阈值 35s）。
 *
 * <p><b>同一 sessionId 允许多条连接</b>：用户可能同时开着多个浏览器标签页/多台设备，
 * 旧实现「后来者顶掉前者」会让两个客户端每 3 秒互相踢下线（前端无限重连、日志刷屏、
 * 且任一方都可能收不到推送）。现在同一 sessionId 注册一组 emitter，推送时广播给全部连接，
 * 断开的连接各自在完成/超时/写失败时移除。</p>
 */
@Slf4j
@Service
public class FaSseHub {

    private static final int MAX_CONNECTIONS = 1000;
    private static final long SSE_TIMEOUT_MS = 3 * 60 * 60 * 1000L;

    /** sessionId(=userId) → 该用户的全部在线连接（同一账号多标签/多设备并行） */
    private final Map<String, List<SseEmitter>> emitters = new ConcurrentHashMap<>();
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
        List<SseEmitter> list = emitters.computeIfAbsent(sessionId, k -> new CopyOnWriteArrayList<>());
        list.add(emitter);

        // 连接结束时（正常完成/超时/异常）只移除自己这一条，不影响同账号其它连接
        Runnable remove = () -> {
            list.remove(emitter);
            if (list.isEmpty()) {
                emitters.remove(sessionId, list);
            }
        };
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(e -> remove.run());

        try {
            // appfa SSETransport 对 type==='connected' 只刷新心跳不派发，首帧用它确认建连
            emitter.send(SseEmitter.event().name("message").data(
                "{\"type\":\"connected\",\"sessionId\":\"" + sessionId + "\"}"));
        } catch (Exception e) {
            // 20261027-chenweihua：首帧写失败不只有 IOException —— 客户端在握手后立刻断开时
            // Spring 会抛 AsyncRequestNotUsableException，emitter 已被收尾时还会抛
            // IllegalStateException("ResponseBodyEmitter has already completed")。
            // 这些都属于「这条连接已不可用」，必须就地移除并吞掉，否则会冒到 MVC 层刷 ERROR 堆栈。
            remove.run();
            log.debug("[FaSseHub] 建连首帧发送失败 sessionId={}: {}", sessionId, e.getMessage());
        }
        return emitter;
    }

    /** 向指定会话推送 JSON 文本；无连接静默跳过（轮询通道兜底） */
    public void push(String sessionId, String json) {
        List<SseEmitter> list = emitters.get(sessionId);
        if (list == null || list.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event().name("message").data(json));
            } catch (Exception e) {
                // 推送失败说明该连接已失效：移除它，其余连接继续
                list.remove(emitter);
                log.debug("[FaSseHub] 推送失败移除连接 sessionId={}: {}", sessionId, e.getMessage());
            }
        }
        if (list.isEmpty()) {
            emitters.remove(sessionId, list);
        }
    }

    public boolean isOnline(String sessionId) {
        List<SseEmitter> list = emitters.get(sessionId);
        return list != null && !list.isEmpty();
    }

    private void sendHeartbeat() {
        long now = System.currentTimeMillis();
        String payload = "{\"type\":\"heartbeat\",\"time\":" + now + "}";
        emitters.forEach((sid, list) -> {
            for (SseEmitter emitter : list) {
                try {
                    emitter.send(SseEmitter.event().name("message").data(payload));
                } catch (Exception e) {
                    list.remove(emitter);
                }
            }
            if (list.isEmpty()) {
                emitters.remove(sid, list);
            }
        });
    }
}
