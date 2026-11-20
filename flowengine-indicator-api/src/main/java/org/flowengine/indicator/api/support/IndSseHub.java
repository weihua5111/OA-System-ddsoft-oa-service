package org.flowengine.indicator.api.support;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.indicator.application.service.OpsQueryService;
import org.flowengine.indicator.domain.model.IndRealtimeItem;
import org.flowengine.indicator.domain.repository.IndRealtimeChannelHealth;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * 20261115-chenweihua
 * SSE 实时值广播枢纽（B5，任务书 §4.3）。
 *
 * <p>为什么 data 行直接发 RealtimeItem[] 数组而不是任务书写的 {type,key,payload,at} 外壳：
 * 前端 stream.ts parseFrame 把 data: 行 JSON 原样当 payload，RealtimePanel.applyPayload
 * 只认数组或 {list:[]}——发外壳会被前端静默丢弃。TS 契约优先于任务书文字，
 * 外壳里的 type/key/at 由前端 openStream 自己补齐。</p>
 *
 * <p>为什么用私有 Jackson2 ObjectMapper：全局 Jackson 配置把 Number 序列化成 String，
 * 而实时值的 value/yoy/curve 前端按 number 用（fmtNum/比较/绘图）。私有 mapper 不受全局
 * 配置波及，与 IndCacheSupport 同一取舍；IndRealtimeItem 上的 tools.jackson 注解在
 * Jackson2 下被忽略，恰好输出原生 number。</p>
 *
 * <p>为什么调度线程要 TenantHelper.dynamic：推送线程没有 SaToken 请求上下文，
 * 租户处理器会回落默认租户并打 warn。订阅时在请求线程捕获租户号，广播时按租户
 * 分组取数（每租户每轮只查一次库），既免 warn 刷屏，也保证多租户数据不串。</p>
 *
 * <p>连接治理：单次连接上限 30 分钟，到期服务端主动 complete，前端 stream.ts 读到
 * 流结束自动降级轮询（5 秒），不会无限长连接；发送失败（IOException/IllegalStateException）
 * 即摘除死连接；心跳注释行每 20 秒防网关空闲断连（任务书要求 15~30 秒）。</p>
 *
 * <p>20261115-chenweihua 实现 IndRealtimeChannelHealth 端口（任务书 §7.5 健康检查覆盖实时通道）：
 * 应用层不得反向 import api（分层规范 §5.4），故由 domain 定义探活契约、本枢纽实现。</p>
 */
@Slf4j
@Component
public class IndSseHub implements IndRealtimeChannelHealth {

    /** 单次连接上限：到期主动 complete，前端检测到流结束自动降级轮询 */
    private static final long CONNECTION_TIMEOUT_MS = 30 * 60 * 1000L;

    /** 值推送周期：任务书 §4.3 秒级链路 ≤10 秒，取 5 秒（与前端轮询兜底同频） */
    private static final long PUSH_INTERVAL_SECONDS = 5;

    /** 心跳周期：任务书 §4.3 要求 15~30 秒，取 20 秒 */
    private static final long HEARTBEAT_INTERVAL_SECONDS = 20;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static {
        MAPPER.setSerializationInclusion(JsonInclude.Include.NON_NULL);
    }

    private final OpsQueryService opsQueryService;
    private final List<Client> clients = new CopyOnWriteArrayList<>();
    private final ScheduledExecutorService scheduler;

    public IndSseHub(OpsQueryService opsQueryService) {
        this.opsQueryService = opsQueryService;
        AtomicInteger seq = new AtomicInteger();
        this.scheduler = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "ind-sse-" + seq.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
        this.scheduler.scheduleAtFixedRate(this::pushValues, PUSH_INTERVAL_SECONDS, PUSH_INTERVAL_SECONDS, TimeUnit.SECONDS);
        this.scheduler.scheduleAtFixedRate(this::heartbeat, HEARTBEAT_INTERVAL_SECONDS, HEARTBEAT_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    /** 订阅一条实时通道；tenantId 由控制器在请求线程（有登录态）捕获 */
    public SseEmitter subscribe(String tenantId) {
        SseEmitter emitter = new SseEmitter(CONNECTION_TIMEOUT_MS);
        Client client = new Client(emitter, tenantId);
        clients.add(client);
        emitter.onCompletion(() -> clients.remove(client));
        emitter.onTimeout(() -> {
            clients.remove(client);
            emitter.complete();
        });
        emitter.onError(t -> clients.remove(client));
        // 首帧立即发：首屏不等 5 秒。SseEmitter 会缓存异步初始化前的发送，初始化后重放
        sendValue(client);
        return emitter;
    }

    /** 值推送：按租户分组，每租户每轮取一次数、序列化一次，广播给该租户全部连接 */
    private void pushValues() {
        if (clients.isEmpty()) {
            return;
        }
        Map<String, List<Client>> byTenant = clients.stream().collect(Collectors.groupingBy(Client::tenantId));
        byTenant.forEach((tenantId, group) -> {
            String json;
            try {
                List<IndRealtimeItem> items = TenantHelper.dynamic(tenantId, opsQueryService::realtime);
                json = MAPPER.writeValueAsString(items);
            } catch (Exception e) {
                // 取数失败只跳过本轮，不断连接：前端还有轮询兜底，下一轮可能自愈
                log.warn("[指标SSE] 实时值取数失败跳过本轮推送 tenant={}：{}", tenantId, e.getMessage());
                return;
            }
            for (Client client : group) {
                try {
                    client.emitter().send(SseEmitter.event().data(json));
                } catch (IOException | IllegalStateException e) {
                    clients.remove(client);
                }
            }
        });
    }

    /** 心跳注释行（: ping）：前端 parseFrame 只取 data: 行，注释行天然被忽略 */
    private void heartbeat() {
        for (Client client : clients) {
            try {
                client.emitter().send(SseEmitter.event().comment(" ping"));
            } catch (IOException | IllegalStateException e) {
                clients.remove(client);
            }
        }
    }

    /** 单连接取数＋发送（首帧用）；取数/序列化失败只告警，发送失败才摘连接 */
    private void sendValue(Client client) {
        String json;
        try {
            List<IndRealtimeItem> items = TenantHelper.dynamic(client.tenantId(), opsQueryService::realtime);
            json = MAPPER.writeValueAsString(items);
        } catch (Exception e) {
            log.warn("[指标SSE] 首帧实时值取数失败 tenant={}：{}", client.tenantId(), e.getMessage());
            return;
        }
        try {
            client.emitter().send(SseEmitter.event().data(json));
        } catch (IOException | IllegalStateException e) {
            clients.remove(client);
        }
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        for (Client client : clients) {
            try {
                client.emitter().complete();
            } catch (Exception e) {
                // 连接可能已断开，complete 失败不影响停机
            }
        }
        clients.clear();
    }

    /**
     * 20261115-chenweihua 实时通道探活（任务书 §7.5）：广播调度器未停机即存活。
     * 为什么不用连接数判定：0 连接是正常空闲态（无人订阅），不是故障。
     */
    @Override
    public boolean isHealthy() {
        return !scheduler.isShutdown();
    }

    /** 20261115-chenweihua 在线连接数仅观测（CopyOnWriteArrayList.size 弱一致，运维观测足够） */
    @Override
    public int activeConnections() {
        return clients.size();
    }

    private record Client(SseEmitter emitter, String tenantId) {
    }
}