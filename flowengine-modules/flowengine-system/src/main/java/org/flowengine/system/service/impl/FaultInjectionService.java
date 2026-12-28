package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysOpsActionEvent;
import org.flowengine.system.mapper.SysOpsActionEventMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * 故障注入状态机（GS-02 WP-6）：slow_model / db / redis / queue 四类，默认关闭。
 *
 * <p>设计约束：</p>
 * <ul>
 *   <li>总开关由 {@code flowengine.fault-injection.enabled} 控制（默认 false）；关闭时 {@link #active(String)}
 *       恒返回 null，各挂载点零分支影响（与未改动前完全等价）；{@link #activate} 显式拒绝。</li>
 *   <li>状态以本节点内存为准（热路径 {@link #active(String)} 只读内存，零 Redis 往返），同时尽力镜像到
 *       Redis（带 TTL）供观测/跨节点查看；Redis 写失败只记 debug 日志并回退本地内存，因此
 *       {@code redis} 注入自身可测（激活 redis 时不写 Redis 镜像）。</li>
 *   <li>TTL 惰性过期：读取时发现过期即移除并视为未激活。</li>
 *   <li>激活/恢复写 {@code sys_ops_action_event}（action=fault.inject），写法沿用 OpsGovernanceActionService，
 *       审计失败不影响状态切换。</li>
 * </ul>
 */
@Slf4j
@Service
public class FaultInjectionService {

    public static final String TYPE_SLOW_MODEL = "slow_model";
    public static final String TYPE_DB = "db";
    public static final String TYPE_REDIS = "redis";
    public static final String TYPE_QUEUE = "queue";
    public static final List<String> TYPES = List.of(TYPE_SLOW_MODEL, TYPE_DB, TYPE_REDIS, TYPE_QUEUE);

    public static final String AUDIT_ACTION = "fault.inject";

    private static final int DEFAULT_TTL_SEC = 300;
    private static final int MAX_TTL_SEC = 86400;
    private static final String REDIS_KEY_PREFIX = "oa:fault:injection:";

    private final SysOpsActionEventMapper eventMapper;
    private final boolean enabled;
    private final ObjectMapper json = new ObjectMapper();
    private final ConcurrentHashMap<String, State> states = new ConcurrentHashMap<>();

    @Autowired
    public FaultInjectionService(ObjectProvider<SysOpsActionEventMapper> eventMapperProvider,
                                 @Value("${flowengine.fault-injection.enabled:false}") boolean enabled) {
        this(eventMapperProvider == null ? null : eventMapperProvider.getIfAvailable(), enabled);
    }

    /** 单测/窄上下文构造：不依赖 Spring 容器。 */
    public FaultInjectionService(SysOpsActionEventMapper eventMapper, boolean enabled) {
        this.eventMapper = eventMapper;
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** 读取某类注入的当前激活状态；关闭 / 未注入 / 已过期一律返回 null（挂载点热路径）。 */
    public ActiveFault active(String type) {
        if (!enabled || type == null) {
            return null;
        }
        State st = states.get(type);
        if (st == null) {
            return null;
        }
        if (st.expiresAtMs <= System.currentTimeMillis()) {
            states.remove(type, st);
            return null;
        }
        return st.toActive();
    }

    /** 激活一类故障注入：params 为挂载点参数（如 injectedLatencyMs/modelTimeoutMs/delayMs/failClosed），ttlSec 缺省 300s。 */
    public Map<String, Object> activate(String type, Map<String, Object> params, Integer ttlSec) {
        if (!enabled) {
            throw new ServiceException("[FAULT_INJECTION_DISABLED] 故障注入未启用（flowengine.fault-injection.enabled=false）");
        }
        String t = normalizeType(type);
        int ttl = ttlSec == null || ttlSec <= 0 ? DEFAULT_TTL_SEC : Math.min(ttlSec, MAX_TTL_SEC);
        Map<String, Object> safeParams = new LinkedHashMap<>();
        if (params != null) {
            for (Map.Entry<String, Object> e : params.entrySet()) {
                if (e.getKey() != null && !e.getKey().isBlank()) {
                    safeParams.put(e.getKey(), e.getValue());
                }
            }
        }
        long now = System.currentTimeMillis();
        State st = new State(safeParams, now, now + ttl * 1000L);
        states.put(t, st);
        mirrorToRedis(t, st, ttl);
        audit(t, "ACTIVE", safeParams, ttl);
        return view(t, st);
    }

    /**
     * 20261227-chenweihua：挂载点真实观测上报（仅当该类注入处于激活且未过期时生效；激活/恢复/过期即重置）。
     * 数值型键保留峰值（如积压量），非数值键直接覆盖（如实际降级路径）；status 透出到该类型视图顶层，
     * 供 /ops/fault-injection 与压测脚本读取真实运行时观测——未上报的字段保持缺失，不伪造零值。
     */
    public void recordObservation(String type, String key, Object value) {
        if (!enabled || type == null || key == null || key.isBlank() || value == null) {
            return;
        }
        State st = states.get(type);
        if (st == null || st.expiresAtMs <= System.currentTimeMillis()) {
            return;
        }
        st.observed.compute(key, (k, old) -> {
            if (value instanceof Number n) {
                if (old instanceof Number o) {
                    return Math.max(o.longValue(), n.longValue());
                }
                return n;
            }
            return value;
        });
    }

    /** 恢复：移除注入状态并删除 Redis 镜像；未激活时也返回成功（幂等）。 */
    public Map<String, Object> deactivate(String type) {
        if (!enabled) {
            throw new ServiceException("[FAULT_INJECTION_DISABLED] 故障注入未启用（flowengine.fault-injection.enabled=false）");
        }
        String t = normalizeType(type);
        State removed = states.remove(t);
        deleteRedisMirror(t);
        audit(t, removed == null ? "NOOP" : "RECOVERED", removed == null ? Map.of() : removed.params, 0);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("type", t);
        out.put("active", false);
        out.put("wasActive", removed != null);
        return out;
    }

    /** 当前状态总览（仅本节点内存状态 + 开关；过期项在读取时清理）。 */
    public Map<String, Object> status() {
        long now = System.currentTimeMillis();
        Map<String, Object> faults = new LinkedHashMap<>();
        List<String> activeTypes = new ArrayList<>();
        for (String t : TYPES) {
            State st = states.get(t);
            if (st != null && st.expiresAtMs <= now) {
                states.remove(t, st);
                st = null;
            }
            if (st == null) {
                Map<String, Object> inactive = new LinkedHashMap<>();
                inactive.put("type", t);
                inactive.put("active", false);
                faults.put(t, inactive);
            } else {
                activeTypes.add(t);
                faults.put(t, view(t, st));
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("enabled", enabled);
        out.put("types", TYPES);
        out.put("active", activeTypes);
        out.put("faults", faults);
        out.put("scope", "local-memory-with-best-effort-redis-mirror");
        return out;
    }

    private String normalizeType(String type) {
        String t = type == null ? "" : type.trim().toLowerCase();
        if (!TYPES.contains(t)) {
            throw new ServiceException("[FAULT_INJECTION_TYPE_INVALID] 不支持的故障类型: " + type + "（支持 " + TYPES + "）");
        }
        return t;
    }

    private Map<String, Object> view(String type, State st) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", type);
        m.put("active", true);
        m.put("params", st.params);
        m.put("activatedAtMs", st.activatedAtMs);
        m.put("expiresAtMs", st.expiresAtMs);
        m.put("remainingMs", Math.max(0L, st.expiresAtMs - System.currentTimeMillis()));
        // 20261227-chenweihua：挂载点上报的真实观测透出到该类型视图顶层（不覆盖核心状态字段）
        for (Map.Entry<String, Object> e : st.observed.entrySet()) {
            m.putIfAbsent(e.getKey(), e.getValue());
        }
        return m;
    }

    /** 写 sys_ops_action_event（fault.inject）；失败只告警不阻断。 */
    private void audit(String type, String result, Map<String, Object> params, int ttlSec) {
        if (eventMapper == null) {
            return;
        }
        try {
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("type", type);
            detail.put("ttlSec", ttlSec);
            detail.put("params", params);
            SysOpsActionEvent ev = new SysOpsActionEvent();
            ev.setTenantId(safeTenantId());
            ev.setAction(AUDIT_ACTION);
            ev.setTarget(type);
            ev.setActorId(safeUserId());
            ev.setResult(result);
            ev.setDetail(json.writeValueAsString(detail));
            ev.setOccurredAt(LocalDateTime.now());
            eventMapper.insert(ev);
        } catch (Throwable e) {
            log.warn("[fault-injection] 审计事件写入失败（不影响注入状态）: {}", e.toString());
        }
    }

    private String safeTenantId() {
        try {
            return TenantIsolationGuard.requireTenantId();
        } catch (Throwable e) {
            try {
                return TenantHelper.getTenantId();
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private Long safeUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Throwable e) {
            return null;
        }
    }

    private void mirrorToRedis(String type, State st, int ttlSec) {
        // 模拟 Redis 不可用时不再写 Redis，保证 redis 注入自身可测；其余类型尽力镜像，失败回退本地内存。
        if (TYPE_REDIS.equals(type)) {
            return;
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("type", type);
            payload.put("params", st.params);
            payload.put("expiresAtMs", st.expiresAtMs);
            RedisUtils.setCacheObject(REDIS_KEY_PREFIX + type, json.writeValueAsString(payload), ttlSec, TimeUnit.SECONDS);
        } catch (Throwable e) {
            log.debug("[fault-injection] Redis 镜像写入失败，已回退本地内存: {}", e.toString());
        }
    }

    private void deleteRedisMirror(String type) {
        if (TYPE_REDIS.equals(type)) {
            return;
        }
        try {
            RedisUtils.deleteObject(REDIS_KEY_PREFIX + type);
        } catch (Throwable e) {
            log.debug("[fault-injection] Redis 镜像删除失败（本地状态已恢复）: {}", e.toString());
        }
    }

    private static final class State {
        private final Map<String, Object> params;
        private final long activatedAtMs;
        private final long expiresAtMs;
        private final ConcurrentHashMap<String, Object> observed = new ConcurrentHashMap<>();

        private State(Map<String, Object> params, long activatedAtMs, long expiresAtMs) {
            this.params = Collections.unmodifiableMap(new LinkedHashMap<>(params));
            this.activatedAtMs = activatedAtMs;
            this.expiresAtMs = expiresAtMs;
        }

        private ActiveFault toActive() {
            return new ActiveFault(params, activatedAtMs, expiresAtMs);
        }
    }

    /** 某类注入的只读快照；挂载点据此读取参数。 */
    public static final class ActiveFault {
        private final Map<String, Object> params;
        private final long activatedAtMs;
        private final long expiresAtMs;

        private ActiveFault(Map<String, Object> params, long activatedAtMs, long expiresAtMs) {
            this.params = params;
            this.activatedAtMs = activatedAtMs;
            this.expiresAtMs = expiresAtMs;
        }

        public Map<String, Object> params() {
            return params;
        }

        public long activatedAtMs() {
            return activatedAtMs;
        }

        public long expiresAtMs() {
            return expiresAtMs;
        }

        public long remainingMs() {
            return Math.max(0L, expiresAtMs - System.currentTimeMillis());
        }

        public long longParam(String key, long fallback) {
            Object v = params.get(key);
            if (v == null) {
                return fallback;
            }
            if (v instanceof Number n) {
                return n.longValue();
            }
            try {
                return Long.parseLong(String.valueOf(v).trim());
            } catch (NumberFormatException e) {
                return fallback;
            }
        }

        public boolean booleanParam(String key, boolean fallback) {
            Object v = params.get(key);
            if (v == null) {
                return fallback;
            }
            if (v instanceof Boolean b) {
                return b;
            }
            String s = String.valueOf(v).trim();
            if ("true".equalsIgnoreCase(s)) {
                return true;
            }
            if ("false".equalsIgnoreCase(s)) {
                return false;
            }
            return fallback;
        }
    }
}
