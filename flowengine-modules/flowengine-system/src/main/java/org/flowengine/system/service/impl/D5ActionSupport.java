package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * D5 执行层共用的租户校验、幂等探测与 Outbox 事件写入：
 * 复用既有 D8ActionSupport 的事务内事件封装，保证 D5 事件与网关事件总线同构。
 */
@Component
@RequiredArgsConstructor
public class D5ActionSupport {

    private final SysActionInvocationMapper invocationMapper;
    private final D8ActionSupport d8Support;

    /** 从租户上下文取当前租户，缺失时以 D5 错误码显式拒绝。 */
    public String tenant() {
        try {
            return TenantIsolationGuard.requireTenantId();
        } catch (ServiceException e) {
            throw new ServiceException("[D5_TENANT_CONTEXT_MISSING] 缺少 D5 Action 租户上下文");
        }
    }

    /** 校验登录与权限码，保证领域服务不依赖网关即能 fail-closed。 */
    public String requirePermission(String permission) {
        LoginUser user = currentUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[D5_UNAUTHENTICATED] 未登录用户不能执行 D5 Action");
        }
        if (!LoginHelper.isSuperAdmin(user.getUserId())
                && (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission))) {
            throw new ServiceException("[D5_FORBIDDEN] 缺少权限: " + permission);
        }
        return tenant();
    }

    public Long actorId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception ignored) {
            return 0L;
        }
    }

    /** 写/草稿入口强制幂等键非空，避免网关重放与服务层直调口径不一致。 */
    public String requireRequestKey(String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            throw new ServiceException("[D5_REQUEST_KEY_REQUIRED] 幂等键 requestKey 不能为空");
        }
        return requestKey.trim();
    }

    public String requireText(String value, String field, String errorCode) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[" + errorCode + "] 缺少必填参数: " + field);
        }
        return value.trim();
    }

    public Long requireId(Long value, String field, String errorCode) {
        return requireValue(value, field, errorCode);
    }

    public <T> T requireValue(T value, String field, String errorCode) {
        if (value == null) {
            throw new ServiceException("[" + errorCode + "] 缺少必填参数: " + field);
        }
        return value;
    }

    /**
     * 解析写操作的幂等键：优先取入参 requestKey；否则按 (租户, actionCode, 参数摘要)
     * 反查网关待确认调用单上的真实 requestKey；直调且无调用单时回退为确定性派生键。
     * 保证 26 条未把 requestKey 列入 input schema 的 Action 仍具备 requestKey 幂等校验。
     */
    public String resolveRequestKey(String actionCode, String explicitKey, Map<String, Object> args) {
        if (explicitKey != null && !explicitKey.isBlank()) {
            return requireRequestKey(explicitKey);
        }
        String tenantId = tenant();
        String digest = sha256(d8Support.writeJson(args == null ? Map.of() : args));
        SysActionInvocation pending = invocationMapper.selectOne(new LambdaQueryWrapper<SysActionInvocation>()
                .eq(SysActionInvocation::getTenantId, tenantId)
                .eq(SysActionInvocation::getActionCode, actionCode)
                .eq(SysActionInvocation::getParamsDigest, digest)
                .eq(SysActionInvocation::getStatus, "PENDING_CONFIRMATION")
                .orderByDesc(SysActionInvocation::getInvocationId)
                .last("LIMIT 1"));
        if (pending == null) {
            pending = invocationMapper.selectOne(new LambdaQueryWrapper<SysActionInvocation>()
                    .eq(SysActionInvocation::getTenantId, tenantId)
                    .eq(SysActionInvocation::getActionCode, actionCode)
                    .eq(SysActionInvocation::getStatus, "PENDING_CONFIRMATION")
                    .orderByDesc(SysActionInvocation::getInvocationId)
                    .last("LIMIT 1"));
        }
        if (pending != null && pending.getRequestKey() != null && !pending.getRequestKey().isBlank()) {
            return pending.getRequestKey().trim();
        }
        return "d5:" + actionCode + ":" + digest.substring(0, 24);
    }

    /** 基于租户与幂等键生成稳定短码，用于项目/问题/目标/KR 编号，支持重放定位同一业务行。 */
    public static String shortCode(String tenantId, String requestKey) {
        return HexFormat.of().formatHex(sha256Bytes(tenantId + ":" + requestKey)).substring(0, 10).toUpperCase();
    }

    private static String sha256(String text) {
        return HexFormat.of().formatHex(sha256Bytes(text));
    }

    private static byte[] sha256Bytes(String text) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("[D5_DIGEST_FAILED] SHA-256 不可用", e);
        }
    }

    /** 把数据库访问异常统一转换为带 [D5_*] 错误码的 ServiceException，不向网关泄漏原始 SQL 异常。 */
    public Map<String, Object> guarded(String errorCode, Supplier<Map<String, Object>> op) {
        try {
            return op.get();
        } catch (ServiceException e) {
            throw e;
        } catch (DataAccessException e) {
            throw new ServiceException("[" + errorCode + "] 数据库访问失败: " + e.getMostSpecificCause().getMessage());
        }
    }

    /** 复用网关 SUCCESS 审计记录做服务层二次幂等防护，防止重复写入业务表与 Outbox。 */
    public boolean alreadyExecuted(String actionCode, String tenantId, String requestKey) {
        SysActionInvocation row = invocationMapper.selectOne(new LambdaQueryWrapper<SysActionInvocation>()
                .eq(SysActionInvocation::getTenantId, tenantId)
                .eq(SysActionInvocation::getActionCode, actionCode)
                .eq(SysActionInvocation::getRequestKey, requestKey)
                .eq(SysActionInvocation::getStatus, "SUCCESS")
                .last("LIMIT 1"));
        return row != null;
    }

    public void appendEvent(String eventType, String aggregateType, String aggregateId,
                            String tenantId, String requestKey, Map<String, Object> body) {
        Map<String, Object> payload = new LinkedHashMap<>(body);
        payload.put("requestKey", requestKey);
        payload.put("actorId", actorId());
        d8Support.appendEvent(eventType, aggregateType, aggregateId, tenantId, payload);
    }

    public static Map<String, Object> result(List<?> items) {
        List<?> rows = items == null ? List.of() : items;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", rows);
        out.put("count", rows.size());
        return out;
    }

    public static Map<String, Object> map() {
        return new LinkedHashMap<>();
    }

    private LoginUser currentUser() {
        try {
            return LoginHelper.getLoginUser();
        } catch (Exception ignored) {
            return null;
        }
    }
}
