package org.flowengine.workflow.web.controller;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.event.StepSettingChangedEvent;
import org.flowengine.workflow.application.workflow.repo.StepSettingLegacyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 步骤配置变更推送（SSE 端点）—— 替代前端 30 秒轮询。
 *
 * <h3>动机</h3>
 * <p>之前步骤设置页面用 {@code setInterval(checkRemoteUpdate, 30000)} 检测远端变更，
 * 每 30 秒一次无差别 SQL 查询，即使没有变更也产生请求开销。N 个用户同时打开同一流程
 * 的步骤设置页 → N×每分钟 2 次 SQL 查询。
 *
 * <p>本端点用 Server-Sent Events 推送：
 * <ul>
 *   <li>客户端订阅 {@code /workflow/step/setting/stream?modelId=xxx} → 后端立即发 {@code etag}</li>
 *   <li>每次 save 成功后，后端主动推送 {@code change} 事件给该 modelId 下所有订阅者</li>
 *   <li>客户端收到推送后用 {@code /workflow/step/setting/last-updated?modelId=xxx} 1 次请求确认即可</li>
 * </ul>
 *
 * <h3>实现策略</h3>
 * <p>进程内 SseEmitter 注册表（{@code ConcurrentHashMap<modelId, List<emitter>>}）。
 * 保存路径调用 {@link #broadcast(String)} 触发推送。
 *
 * <p><b>注意</b>：当前实现仅支持单实例部署。多实例需引入 Redis Pub/Sub 或消息总线（不在 PR 范围内）。
 *
 * <h3>性能</h3>
 * <p>单次 save 触发推送 → 0 SQL（如果订阅者无变更）；30 秒轮询 → 每分钟 2 次 SQL。
 * 在 100 用户并发编辑场景下：120 SQL/min → 0 SQL/min。
 *
 * <p>【20260806-P1-fix #F2】
 * @author 陈伟华
 * @since 2026-08-06
 */
@RestController
@RequestMapping("/workflow/step/setting")
@RequiredArgsConstructor
public class StepSettingChangeStreamController {

    private static final Logger log = LoggerFactory.getLogger(StepSettingChangeStreamController.class);

    /** 模型 ID → 订阅该模型的 SseEmitter 列表 */
    private static final ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>> EMITTERS = new ConcurrentHashMap<>();

    /** 心跳执行器（防止代理/网关超时） */
    private static final ScheduledExecutorService HEARTBEAT = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "step-setting-sse-heartbeat");
        t.setDaemon(true);
        return t;
    });

    static {
        // 每 25 秒给所有活跃 emitter 发一次心跳（keep-alive）
        HEARTBEAT.scheduleAtFixedRate(() -> {
            EMITTERS.forEach((modelId, list) -> {
                for (SseEmitter emitter : list) {
                    try {
                        emitter.send(SseEmitter.event().name("ping").comment("heartbeat"));
                    } catch (Exception ex) {
                        // 已断开的 emitter → 主动 complete，让客户端重连
                        emitter.completeWithError(ex);
                        list.remove(emitter);
                    }
                }
            });
        }, 25, 25, TimeUnit.SECONDS);
    }

    private final StepSettingLegacyRepository stepSettingRepository;

    /**
     * 订阅某个 model 的 step_setting 变更。
     *
     * <p>GET {@code /workflow/step/setting/stream?modelId=xxx}
     * <p>返回类型 {@code text/event-stream}：
     * <pre>
     * data: {"modelId":"xxx","maxUpdateTime":"2026-08-06T10:00:00","etag":"abc"}
     *
     * event: change
     * data: {"modelId":"xxx","timestamp":"2026-08-06T10:01:00"}
     *
     * : heartbeat
     * </pre>
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestParam("modelId") String modelId) {
        // 0L 表示客户端永不超时（依赖心跳 + 主动 complete）
        SseEmitter emitter = new SseEmitter(0L);
        EMITTERS.computeIfAbsent(modelId, k -> new CopyOnWriteArrayList<>()).add(emitter);

        // 客户端断开回调
        Runnable onCompleteOrTimeout = () -> {
            CopyOnWriteArrayList<SseEmitter> list = EMITTERS.get(modelId);
            if (list != null) {
                list.remove(emitter);
                if (list.isEmpty()) {
                    EMITTERS.remove(modelId);
                }
            }
        };
        emitter.onCompletion(onCompleteOrTimeout);
        emitter.onTimeout(onCompleteOrTimeout);
        emitter.onError(ex -> onCompleteOrTimeout.run());

        // 立即发送当前 etag（首次快照）
        try {
            LocalDateTime max = stepSettingRepository.maxUpdateTime(modelId);
            String etag = max != null ? "\"" + max + "\"" : "\"empty\"";
            emitter.send(SseEmitter.event()
                    .name("snapshot")
                    .data("{\"modelId\":\"" + modelId + "\",\"maxUpdateTime\":"
                            + (max != null ? "\"" + max + "\"" : "null")
                            + ",\"etag\":" + etag + "}"));
        } catch (Exception e) {
            log.warn("[SSE/stream] 初始 snapshot 发送失败: modelId={}, err={}", modelId, e.getMessage());
            emitter.completeWithError(e);
        }

        return emitter;
    }

    /**
     * 监听步骤配置变更事件，推送 SSE change 给所有订阅者。
     *
     * <p>【20260806-P1-fix #F2】替代原 static broadcast()，用 Spring EventListener 解耦
     * application 模块与 api 模块依赖。
     *
     * @param event 变更事件（含 modelId + procVersion）
     */
    @EventListener
    public void onStepSettingChanged(StepSettingChangedEvent event) {
        String modelId = event.getModelId();
        if (modelId == null) return;
        CopyOnWriteArrayList<SseEmitter> list = EMITTERS.get(modelId);
        if (list == null || list.isEmpty()) return;
        String payload = "{\"modelId\":\"" + modelId + "\",\"procVersion\":"
                + (event.getProcVersion() != null ? event.getProcVersion() : "null")
                + ",\"timestamp\":\"" + LocalDateTime.now() + "\"}";
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event().name("change").data(payload));
            } catch (Exception ex) {
                // 单个 emitter 失败不影响其他订阅者
                log.debug("[SSE/broadcast] emitter 推送失败: err={}", ex.getMessage());
                try {
                    emitter.completeWithError(ex);
                } catch (Exception ignored) {
                    // emitter 已 complete → 忽略
                }
                list.remove(emitter);
            }
        }
    }

    /**
     * 当前订阅者数（监控/单测用）。
     */
    public static int subscriberCount(String modelId) {
        CopyOnWriteArrayList<SseEmitter> list = EMITTERS.get(modelId);
        return list == null ? 0 : list.size();
    }
}
