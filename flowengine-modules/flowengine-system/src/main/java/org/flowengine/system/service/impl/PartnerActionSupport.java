package org.flowengine.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysActionInvocation;
import org.flowengine.system.mapper.SysActionInvocationMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Component;

/**
 * 伙伴域 Action 执行层共用的租户/权限/幂等/Outbox 支撑。
 *
 * <p>口径与 D5 域一致（{@link D5ActionSupport}）：权限、幂等键、审计与事件
 * 均由 Action Gateway 闸门 + 领域端口双层保障；本类只做「缺上下文即显式拒绝」，
 * 不吞异常、不伪造成功。
 */
@Component
@RequiredArgsConstructor
public class PartnerActionSupport {

    private final D5ActionSupport d5Support;
    private final SysActionInvocationMapper invocationMapper;

    /** 校验登录与权限码，返回当前租户；未登录/缺权限按伙伴域错误码 fail-closed。 */
    public String requirePermission(String permission) {
        try {
            return d5Support.requirePermission(permission);
        } catch (ServiceException e) {
            String message = e.getMessage();
            if (message != null && message.contains("[D5_UNAUTHENTICATED]")) {
                throw new ServiceException("[PARTNER_UNAUTHENTICATED] 未登录用户不能执行伙伴域 Action");
            }
            if (message != null && message.contains("[D5_FORBIDDEN]")) {
                throw new ServiceException("[PARTNER_FORBIDDEN] 缺少权限: " + permission);
            }
            throw e;
        }
    }

    /** 写动作入口强制幂等键非空，避免网关重放与服务层直调口径不一致。 */
    public String requireRequestKey(String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            throw new ServiceException("[PARTNER_REQUEST_KEY_REQUIRED] 幂等键 requestKey 不能为空");
        }
        return requestKey.trim();
    }

    /**
     * 解析写动作幂等键：优先取入参 requestKey；缺失时按 (租户, actionCode, 参数摘要)
     * 反查网关待确认调用单上的真实 requestKey；仍无则回退确定性派生键，
     * 保证未把 requestKey 列入 input schema 的 Action 也具备幂等键。
     */
    public String resolveRequestKey(String actionCode, String explicitKey, java.util.Map<String, Object> args) {
        if (explicitKey != null && !explicitKey.isBlank()) {
            return requireRequestKey(explicitKey);
        }
        return d5Support.resolveRequestKey(actionCode, null, args);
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

    /** 事务内写标准 EventEnvelope 到 Outbox，由事件中继器异步投递。 */
    public void appendEvent(String eventType, String aggregateType, String aggregateId,
                            String tenantId, String requestKey, java.util.Map<String, Object> body) {
        d5Support.appendEvent(eventType, aggregateType, aggregateId, tenantId, requestKey, body);
    }

    public Long actorId() {
        return d5Support.actorId();
    }

    public String tenant() {
        return d5Support.tenant();
    }
}
