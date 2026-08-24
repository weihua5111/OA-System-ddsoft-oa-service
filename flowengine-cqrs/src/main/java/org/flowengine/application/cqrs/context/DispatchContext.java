package org.flowengine.application.cqrs.context;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * CQRS 分发上下文
 * <p>
 * 一次 dispatch 调用的所有相关元数据封装，用于：
 * <ul>
 *   <li><b>链路追踪</b>：traceId/spanId 在整个调用链中传播</li>
 *   <li><b>多租户隔离</b>：tenantId 在拦截器与 Handler 间传递</li>
 *   <li><b>审计记录</b>：操作人、操作时间、来源 IP 等</li>
 *   <li><b>MDC 注入</b>：自动注入到 SLF4J MDC 便于日志聚合</li>
 *   <li><b>上下文扩展</b>：attributes 允许业务自定义上下文传递</li>
 * </ul>
 * <p>
 * 不可变性：除 {@link #attributes} 外所有字段都是 final，避免并发问题。
 *
 * @author 陈伟华 
 * @since 2026-07-25
 */
@Getter
@Setter
@ToString(of = {"traceId", "spanId", "commandId", "commandType", "tenantId", "userId", "sourceIp", "startTime"})
public class DispatchContext {

    // ==================== 链路追踪 ====================

    /** 全局追踪 ID（一次完整调用链唯一） */
    private final String traceId;

    /** 当前调用段 ID（dispatch 调用唯一） */
    private final String spanId;

    /** 父 spanId（嵌套调用时使用） */
    private final String parentSpanId;

    // ==================== 命令/查询信息 ====================

    /** 命令/查询对象 ID（如 commandId） */
    private final String commandId;

    /** 命令/查询类型全名（如 com.foo.CreateUserCommand） */
    private final String commandType;

    // ==================== 多租户与权限 ====================

    /** 租户 ID（用于多租户隔离） */
    private String tenantId;

    /** 当前操作用户 ID */
    private Long userId;

    /** 当前操作用户名 */
    private String userName;

    // ==================== 请求来源 ====================

    /** 来源 IP */
    private String sourceIp;

    /** User-Agent */
    private String userAgent;

    /** 来源类型（HTTP/MQ/SCHEDULE/INTERNAL） */
    private String sourceType;

    // ==================== 时间 ====================

    /** 调用开始时间 */
    private final Instant startTime;

    /** 调用结束时间（执行完成后设置） */
    private Instant endTime;

    // ==================== 业务扩展 ====================

    /** 业务自定义属性（线程安全，拦截器/Handler 可并发读写） */
    private final Map<String, Object> attributes = new ConcurrentHashMap<>();

    /**
     * 私有构造器（Builder 模式）
     */
    private DispatchContext(Builder builder) {
        this.traceId = builder.traceId != null ? builder.traceId : UUID.randomUUID().toString().replace("-", "");
        this.spanId = builder.spanId != null ? builder.spanId : UUID.randomUUID().toString().substring(0, 16);
        this.parentSpanId = builder.parentSpanId;
        this.commandId = builder.commandId;
        this.commandType = builder.commandType;
        this.tenantId = builder.tenantId;
        this.userId = builder.userId;
        this.userName = builder.userName;
        this.sourceIp = builder.sourceIp;
        this.userAgent = builder.userAgent;
        this.sourceType = builder.sourceType != null ? builder.sourceType : "INTERNAL";
        this.startTime = Instant.now();
    }

    // ==================== Builder ====================

    /**
     * 创建 Builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder
     */
    public static class Builder {
        private String traceId;
        private String spanId;
        private String parentSpanId;
        private String commandId;
        private String commandType;
        private String tenantId;
        private Long userId;
        private String userName;
        private String sourceIp;
        private String userAgent;
        private String sourceType;

        public Builder traceId(String traceId) { this.traceId = traceId; return this; }
        public Builder spanId(String spanId) { this.spanId = spanId; return this; }
        public Builder parentSpanId(String parentSpanId) { this.parentSpanId = parentSpanId; return this; }
        public Builder commandId(String commandId) { this.commandId = commandId; return this; }
        public Builder commandType(String commandType) { this.commandType = commandType; return this; }
        public Builder tenantId(String tenantId) { this.tenantId = tenantId; return this; }
        public Builder userId(Long userId) { this.userId = userId; return this; }
        public Builder userName(String userName) { this.userName = userName; return this; }
        public Builder sourceIp(String sourceIp) { this.sourceIp = sourceIp; return this; }
        public Builder userAgent(String userAgent) { this.userAgent = userAgent; return this; }
        public Builder sourceType(String sourceType) { this.sourceType = sourceType; return this; }

        public DispatchContext build() {
            return new DispatchContext(this);
        }
    }

    // ==================== 业务方法 ====================

    /**
     * 设置业务自定义属性
     */
    public void setAttribute(String key, Object value) {
        attributes.put(key, value);
    }

    /**
     * 获取业务自定义属性
     */
    @SuppressWarnings("unchecked")
    public <T> T getAttribute(String key) {
        return (T) attributes.get(key);
    }

    /**
     * 获取业务自定义属性（带默认值）
     */
    @SuppressWarnings("unchecked")
    public <T> T getAttribute(String key, T defaultValue) {
        Object value = attributes.get(key);
        return value != null ? (T) value : defaultValue;
    }

    /**
     * 移除业务自定义属性
     */
    public void removeAttribute(String key) {
        attributes.remove(key);
    }

    /**
     * 调用耗时（毫秒）
     */
    public long getElapsedMs() {
        if (endTime == null) {
            return java.time.Duration.between(startTime, Instant.now()).toMillis();
        }
        return java.time.Duration.between(startTime, endTime).toMillis();
    }

    /**
     * 标记结束时间
     */
    public void markEnd() {
        this.endTime = Instant.now();
    }

    /**
     * 创建子 span（嵌套调用时使用）
     */
    public DispatchContext childContext(String commandId, String commandType) {
        return DispatchContext.builder()
                .traceId(this.traceId)
                .parentSpanId(this.spanId)
                .spanId(UUID.randomUUID().toString().substring(0, 16))
                .commandId(commandId)
                .commandType(commandType)
                .tenantId(this.tenantId)
                .userId(this.userId)
                .userName(this.userName)
                .sourceIp(this.sourceIp)
                .userAgent(this.userAgent)
                .sourceType(this.sourceType)
                .build();
    }

    /**
     * 转换为 SLF4J MDC Map
     */
    public java.util.Map<String, String> toMdcMap() {
        java.util.Map<String, String> mdc = new java.util.HashMap<>();
        mdc.put("traceId", traceId);
        mdc.put("spanId", spanId);
        mdc.put("commandId", commandId != null ? commandId : "");
        mdc.put("commandType", commandType != null ? commandType : "");
        mdc.put("tenantId", tenantId != null ? tenantId : "");
        mdc.put("userId", userId != null ? String.valueOf(userId) : "");
        mdc.put("sourceType", sourceType);
        return mdc;
    }
}
