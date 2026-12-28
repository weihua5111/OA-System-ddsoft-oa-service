package org.flowengine.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.app.web.domain.vo.SystemUserConfigVo;
import org.flowengine.app.web.service.ISystemUserConfigService;
import org.flowengine.app.web.service.SettingsActionPort;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.domain.event.AiEventOutbox.OutboxMessage;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 基础设置页（/svc/basic）用户配置 Action 的领域服务统一入口（BASIC-SETTINGS-01）。
 *
 * <p>传统 REST（{@code SystemUserConfigController} /system/user-config/{configType}）与
 * Action Gateway（{@code SettingsActionExtension} settings.config.*）共用本端口：
 * 配置类型白名单、内容大小上限与落库全部复用既有 {@link ISystemUserConfigService}，
 * 不复制查询/写入逻辑、不直写 Mapper。
 *
 * <p>安全边界（个人设置「仅本人」）：必须已登录且存在租户上下文；只读取/写入当前登录用户自己的配置，
 * 不接受调用方指定 userId；任何跨用户请求显式拒绝。写操作在 {@code @Transactional} 内写
 * {@code ai_outbox_event}（事件 {@code UserConfigSaved}，payload 只记录内容摘要与长度，不落原文），
 * Outbox 未装配时 fail-closed 拒绝提交，失败整体回滚。
 */
@Service
public class SettingsActionService implements SettingsActionPort {

    /** 领域权限常量（与 spec/actions/settings.config.*.json 的 permissions 逐字一致）。 */
    public static final String PERM_CONFIG_QUERY = "system:user-config:query";
    public static final String PERM_CONFIG_SAVE = "system:user-config:save";

    public static final String ACTION_SAVE = "settings.config.save";
    public static final String EVENT_CONFIG_SAVED = "UserConfigSaved";
    public static final String AGGREGATE_USER_CONFIG = "UserConfig";

    private final ISystemUserConfigService userConfigService;
    private final ObjectProvider<AiEventOutbox> outboxProvider;
    private final ObjectMapper objectMapper;

    public SettingsActionService(ISystemUserConfigService userConfigService,
                                 ObjectProvider<AiEventOutbox> outboxProvider,
                                 ObjectMapper objectMapper) {
        this.userConfigService = userConfigService;
        this.outboxProvider = outboxProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<SystemUserConfigVo> listCurrentUserConfigs() {
        requireCurrentActor();
        List<SystemUserConfigVo> rows = userConfigService.listByCurrentUser();
        return rows == null ? List.of() : rows;
    }

    @Override
    public SystemUserConfigVo getCurrentUserConfig(String configType) {
        requireCurrentActor();
        String type = trimToNull(configType);
        if (type == null) {
            return null;
        }
        return userConfigService.get(type);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SystemUserConfigVo saveCurrentUserConfig(String configType, String configContent, String requestKey) {
        Actor actor = requireCurrentActor();
        String type = trimToNull(configType);
        if (type == null) {
            throw new ServiceException("[SETTINGS_CONFIG_TYPE_REQUIRED] 配置类型不能为空");
        }
        if (configContent == null) {
            throw new ServiceException("[SETTINGS_CONFIG_CONTENT_REQUIRED] configContent 不能为空");
        }
        // 既有服务负责白名单校验（不支持的配置类型）与 1MB 上限校验，保持传统接口错误语义不变
        SystemUserConfigVo before = userConfigService.get(type);
        userConfigService.save(type, configContent);
        SystemUserConfigVo after = userConfigService.get(type);
        if (after == null) {
            throw new ServiceException("[SETTINGS_SAVE_FAILED] 配置保存后未能回读");
        }
        boolean created = before == null;
        appendOutbox(EVENT_CONFIG_SAVED, AGGREGATE_USER_CONFIG,
                after.getId() == null ? type : String.valueOf(after.getId()),
                actor, "user:" + actor.userId(),
                eventBody(actor, type, created ? "CREATE" : "UPDATE", configContent, requestKey));
        return after;
    }

    /** 登录 + 租户 + 本人校验：个人设置只允许当前登录用户操作自己的数据，fail-closed。 */
    private Actor requireCurrentActor() {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[SETTINGS_UNAUTHENTICATED] 未登录用户不能访问个人设置");
        }
        String tenantId = TenantIsolationGuard.requireTenantId();
        return new Actor(user.getUserId(), tenantId);
    }

    private Map<String, Object> eventBody(Actor actor, String configType, String operation,
                                          String configContent, String requestKey) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", actor.userId());
        body.put("tenantId", actor.tenantId());
        body.put("configType", configType);
        body.put("operation", operation);
        body.put("contentDigest", sha256(configContent));
        body.put("contentLength", configContent.length());
        if (requestKey != null && !requestKey.isBlank()) {
            body.put("requestKey", requestKey.trim());
        }
        return body;
    }

    /** 同事务写 ai_outbox_event（EventEnvelope）；未装配 Outbox 时拒绝提交，不静默丢事件。 */
    private void appendOutbox(String eventType, String aggregateType, String aggregateId, Actor actor,
                              String partitionKey, Map<String, Object> body) {
        AiEventOutbox outbox = outboxProvider == null ? null : outboxProvider.getIfAvailable();
        if (outbox == null) {
            throw new ServiceException("[SETTINGS_OUTBOX_UNAVAILABLE] Outbox 未装配，写操作拒绝提交");
        }
        String eventId = UUID.randomUUID().toString();
        String trace = MDC.get("traceId");
        String correlationId = trace == null || trace.isBlank() ? eventId : trace;
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("event", eventType);
        envelope.put("occurredAt", LocalDateTime.now().toString());
        envelope.put("tenantId", actor.tenantId());
        envelope.put("aggregateId", aggregateId);
        envelope.put("correlationId", correlationId);
        envelope.put("operatorId", actor.userId());
        if (trace != null && !trace.isBlank()) {
            envelope.put("traceId", trace);
        }
        envelope.put("body", body);
        String json;
        try {
            json = objectMapper.writeValueAsString(envelope);
        } catch (Exception e) {
            throw new ServiceException("[SETTINGS_EVENT_SERIALIZE_FAILED] Outbox 事件序列化失败: " + eventType);
        }
        outbox.append(new OutboxMessage(eventId, eventType, aggregateType, aggregateId,
            actor.tenantId(), partitionKey, json));
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new ServiceException("[SETTINGS_DIGEST_FAILED] 配置内容摘要计算失败");
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record Actor(Long userId, String tenantId) {
    }
}
