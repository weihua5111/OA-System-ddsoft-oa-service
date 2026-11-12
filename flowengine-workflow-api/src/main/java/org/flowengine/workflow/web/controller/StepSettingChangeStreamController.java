package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.workflow.application.workflow.event.StepSettingChangedEvent;
import org.flowengine.workflow.common.cluster.StepSettingClusterBridge;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepSettingCacheService;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
 * <p><b>集群支持（2026-10-05-chenweihua，审计 §9.3 C3）</b>：本机投递之外，再通过
 * {@link StepSettingClusterBridge} 向 Redis 广播一次；其他实例收到后只投递各自的订阅者
 * （origin 自跳过，防本机重复）。Redis 不可用时自动降级为单实例模式，不影响保存主链路。
 *
 * <h3>性能</h3>
 * <p>单次 save 触发推送 → 0 SQL（如果订阅者无变更）；30 秒轮询 → 每分钟 2 次 SQL。
 * 在 100 用户并发编辑场景下：120 SQL/min → 0 SQL/min。
 *
 * <h3>鉴权（2026-10-12-chenweihua）</h3>
 * <p>订阅端点 {@code /stream} 只认连接票据（{@code ?ticket=}）：EventSource 发不出
 * Authorization 头，sa-token 亦关闭了 cookie 读取（is-read-cookie: false，防 CSRF），
 * 沿用 SaInterceptor 的 header 鉴权在浏览器里必然 401。票据由
 * {@code POST /auth/connection-ticket} 从已登录会话签发（60 秒短时效），
 * 与 IM SSE、通用 {@code /api/sse} 同一套机制，详见 {@link #stream}。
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

    private final StepSettingRepository stepSettingRepository;
    /**
     * 2026-10-05-chenweihua（审计 §9.3 C3）：跨实例广播桥。
     * 本机订阅者直接投递，其他实例经 Redis Pub/Sub 转发后再各自投递。
     */
    private final StepSettingClusterBridge clusterBridge;
    /**
     * 2026-10-05-chenweihua（审计 §9.3 C1 + C3）：收到"他机"变更时按版本整体失效本机读缓存，
     * 把跨实例的脏读窗口从 60 秒 TTL 压缩到一次广播的时延。
     */
    private final StepSettingCacheService stepSettingCacheService;

    /**
     * 2026-10-12-chenweihua：长连接票据服务。
     * <p>sa-token 已关闭 cookie 鉴权（is-read-cookie: false，从源头防 CSRF），而 EventSource
     * 发不出 Authorization 请求头——本端点若继续只靠 SaInterceptor 从 header 取 token，
     * 浏览器里永远 401。改用 POST /auth/connection-ticket 从已登录会话签发的 60 秒短时效票据，
     * 与 IM SSE（ImTransportController#sseConnect）、通用 /api/sse（SseController#connect）同一套机制。
     */
    private final ConnectionTicketService connectionTicketService;

    /**
     * 2026-10-05-chenweihua（审计 §9.3 C3）：把本机的投递回调注册进广播桥。
     * <p>用 setter 注册而非构造注入，避免与 {@link StepSettingClusterBridge} 形成循环依赖。
     * <p>该回调只在"他机发来的消息"上触发（origin 自跳过在桥内完成）。
     */
    @PostConstruct
    void registerClusterDeliverer() {
        clusterBridge.setLocalDeliverer(this::onRemoteChange);
    }

    /**
     * 订阅某个 model 的 step_setting 变更。
     *
     * <p>GET {@code /workflow/step/setting/stream?modelId=xxx&procVersion=8}
     * <p>返回类型 {@code text/event-stream}：
     * <pre>
     * data: {"modelId":"xxx","procVersion":8,"maxUpdateTime":"2026-08-06T10:00:00","etag":"abc"}
     *
     * event: change
     * data: {"modelId":"xxx","procVersion":8,"timestamp":"2026-08-06T10:01:00"}
     *
     * : heartbeat
     * </pre>
     *
     * <p><b>版本维度（2026-10-05-chenweihua，审计修订）</b>：前端步骤设置页始终针对某个具体版本编辑，
     * 因此订阅按 {@code (modelId, procVersion)} 精确匹配 —— 同版本才推送。原实现按 modelId 全局订阅、
     * 首帧 etag 取跨版本 {@code MAX(update_time)}，会让"编辑版本 A"的用户被"版本 B 的保存"打扰，
     * 且首帧 etag 与 {@code /last-updated?procVersion} 口径不一致，导致前端误判"有远端更新"。
     *
     * @param modelId     模型 ID（必填）
     * @param procVersion 流程版本号（可空；为空时退化为"该模型全部版本"的旧行为）
     *
     * <p><b>鉴权（2026-10-12-chenweihua）</b>：只认连接票据 {@code ?ticket=xxx}。
     * EventSource 无法携带自定义请求头，sa-token 又关闭了 cookie 读取
     * （is-read-cookie: false，防 CSRF），此前依赖 SaInterceptor 从 header 取 token 的
     * 写法在浏览器里必然 401，页面表现为 SSE 无限重连。票据由前端先用带 Authorization 头的
     * {@code POST /auth/connection-ticket} 换取，60 秒失效；票据无效时返回 401，
     * 让 EventSource 触发 onerror，前端重连时会重新换票自愈。
     */
    @SaIgnore
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(@RequestParam("modelId") String modelId,
                                             @RequestParam(value = "procVersion", required = false) Integer procVersion,
                                             HttpServletRequest request) {
        // 票据换回的 access token 只在本方法内使用，不会回传给客户端
        String ticket = request.getParameter(ConnectionTicketService.PARAM);
        String ticketToken = connectionTicketService.resolve(ticket, "sse");
        if (ticketToken == null) {
            log.warn("[SSE/stream] 连接被拒绝: 缺少有效连接票据, modelId={}", modelId);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        // 0L 表示客户端永不超时（依赖心跳 + 主动 complete）
        SseEmitter emitter = new SseEmitter(0L);
        // 订阅键按版本隔离，与前端"按版本编辑"的语义严格对齐
        String topicKey = subscribeKey(modelId, procVersion);
        EMITTERS.computeIfAbsent(topicKey, k -> new CopyOnWriteArrayList<>()).add(emitter);

        // 客户端断开回调
        Runnable onCompleteOrTimeout = () -> {
            CopyOnWriteArrayList<SseEmitter> list = EMITTERS.get(topicKey);
            if (list != null) {
                list.remove(emitter);
                if (list.isEmpty()) {
                    EMITTERS.remove(topicKey);
                }
            }
        };
        emitter.onCompletion(onCompleteOrTimeout);
        // 20261017-chenweihua：原先 onTimeout 与 onCompletion 共用同一个纯清理回调，
        // 少了 complete()。SSE 超时到期时容器已经把这次异步请求判死，不 complete
        // 就等于把一个到期请求留在原地，Spring 会为每个到期的 emitter 抛
        // AsyncRequestTimeoutException 并刷出整条 ERROR 全栈 —— 与 IM 侧
        // ImSseService 的 SSE_TIMEOUT_MS 到期刷屏是同一个缺陷（那边已在
        // 20261017 修复）。这里与本仓库 SSE 的既有正确写法对齐（StudioAiController）：
        // 超时走「清理 + complete」，让连接干净收尾而不是悬挂。
        //
        // 说明：当前构造用的是 new SseEmitter(0L)，0 表示容器侧永不超时，
        // 因此这个回调当前不会被触发；补 complete() 是消除隐患，避免后续有人
        // 把它改成有限超时（那时用来回收僵尸连接）立刻踩回同一个坑。
        // complete() 会再触发一次 onCompletion，onCompleteOrTimeout 内部的
        // EMITTERS.remove 对不存在的 key 是幂等的，重入无副作用。
        emitter.onTimeout(() -> {
            onCompleteOrTimeout.run();
            emitter.complete();
        });
        emitter.onError(ex -> onCompleteOrTimeout.run());

        // 立即发送当前 etag（首次快照）—— 与 /last-updated 同口径：有版本按版本，无版本才跨版本
        try {
            LocalDateTime max = (procVersion != null && procVersion >= 1)
                    ? stepSettingRepository.maxUpdateTimeByVersion(modelId, procVersion)
                    : stepSettingRepository.maxUpdateTime(modelId);
            String etag = max != null ? "\"" + max + "\"" : "\"empty\"";
            emitter.send(SseEmitter.event()
                    .name("snapshot")
                    .data("{\"modelId\":\"" + modelId + "\",\"procVersion\":"
                            + (procVersion != null ? procVersion : "null")
                            + ",\"maxUpdateTime\":"
                            + (max != null ? "\"" + max + "\"" : "null")
                            + ",\"etag\":" + etag + "}"));
        } catch (Exception e) {
            log.warn("[SSE/stream] 初始 snapshot 发送失败: modelId={}, err={}", modelId, e.getMessage());
            emitter.completeWithError(e);
        }

        return ResponseEntity.ok(emitter);
    }

    /** 订阅键：有版本 → {@code modelId#procVersion}；无版本 → {@code modelId}（兼容旧客户端） */
    private static String subscribeKey(String modelId, Integer procVersion) {
        return procVersion == null ? modelId : modelId + "#" + procVersion;
    }

    /**
     * 监听步骤配置变更事件，推送给订阅者。
     *
     * <p>【20260806-P1-fix #F2】替代原 static broadcast()，用 Spring EventListener 解耦
     * application 模块与 api 模块依赖。
     *
     * <p>【2026-10-05-chenweihua（审计 §9.3 C3）】改为两步：
     * <ol>
     *   <li>本机投递（不经 Redis，零额外延迟）</li>
     *   <li>向 Redis 广播一次，让订阅在其他实例上的用户也能实时收到</li>
     * </ol>
     * 注意：即使本机没有任何订阅者也要广播 —— 订阅者可能在别的实例上。
     *
     * @param event 变更事件（含 modelId + procVersion）
     */
    @EventListener
    public void onStepSettingChanged(StepSettingChangedEvent event) {
        String modelId = event.getModelId();
        if (modelId == null) {
            return;
        }
        // 1. 本机订阅者
        deliverLocal(modelId, event.getProcVersion());
        // 2. 其他实例（本机再次收到时由 origin 自跳过，不会重复投递）
        clusterBridge.publish(modelId, event.getProcVersion());
    }

    /**
     * 2026-10-05-chenweihua（审计 §9.3 C3）：处理"他机"的变更消息。
     * <p>只在非 origin 实例上执行（自跳过在 {@link StepSettingClusterBridge} 内完成）。
     *
     * @param modelId     变更的流程模型
     * @param procVersion 变更的版本号（可能为 null）
     */
    private void onRemoteChange(String modelId, Integer procVersion) {
        // 他机已写入新数据 → 本机缓存必然过期，按版本整体失效（SCAN），避免 TTL 窗口内脏读
        try {
            stepSettingCacheService.evictVersion(modelId, procVersion);
        } catch (Exception e) {
            log.warn("[SSE/cluster] 版本级缓存失效失败（TTL 兜底）: modelId={}, err={}", modelId, e.getMessage());
        }
        // 20261111-chenweihua：详情页布局配置本机缓存同步整体清空 —— 他机改了配置，
        // 本机不能等 TTL 过期才生效（key 的 modelId 形态与消息里的可能是两种，故不做精确删）。
        try {
            stepSettingCacheService.clearLayouts();
        } catch (Exception e) {
            log.warn("[SSE/cluster] 布局缓存失效失败（TTL 兜底）: modelId={}, err={}", modelId, e.getMessage());
        }
        deliverLocal(modelId, procVersion);
    }

    /**
     * 把 change 事件投递给本机订阅该 (modelId, procVersion) 的所有 SseEmitter。
     *
     * <p>投递范围（2026-10-05-chenweihua，审计修订）：
     * <ul>
     *   <li>精确版本订阅者 {@code modelId#procVersion} —— 与本次变更同版本</li>
     *   <li>跨版本订阅者 {@code modelId} —— 旧客户端未传版本，保持兼容</li>
     * </ul>
     * 单个 emitter 失败不影响其他订阅者。
     */
    private void deliverLocal(String modelId, Integer procVersion) {
        String payload = "{\"modelId\":\"" + modelId + "\",\"procVersion\":"
                + (procVersion != null ? procVersion : "null")
                + ",\"timestamp\":\"" + LocalDateTime.now() + "\"}";

        // 1) 同版本订阅者
        if (procVersion != null) {
            sendToTopic(subscribeKey(modelId, procVersion), payload);
        }
        // 2) 未指定版本的订阅者（兼容）：任何版本变更都通知
        sendToTopic(modelId, payload);
    }

    /** 向某个订阅键下的所有 emitter 投递；失败的 emitter 主动 complete 并摘除 */
    private void sendToTopic(String topicKey, String payload) {
        CopyOnWriteArrayList<SseEmitter> list = EMITTERS.get(topicKey);
        if (list == null || list.isEmpty()) {
            return;
        }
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
     *
     * @param modelId 模型 ID
     * @param procVersion 版本号；为 null 时统计"未指定版本"的订阅者
     */
    public static int subscriberCount(String modelId, Integer procVersion) {
        CopyOnWriteArrayList<SseEmitter> list = EMITTERS.get(subscribeKey(modelId, procVersion));
        return list == null ? 0 : list.size();
    }

    /**
     * 全部订阅者总数（监控/单测用）。
     */
    public static int totalSubscriberCount() {
        int total = 0;
        for (CopyOnWriteArrayList<SseEmitter> list : EMITTERS.values()) {
            total += list.size();
        }
        return total;
    }
}
