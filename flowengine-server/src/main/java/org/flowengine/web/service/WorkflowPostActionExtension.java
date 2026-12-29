package org.flowengine.web.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.infrastructure.capability.CapabilityRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 流程审批后执行（W4）Action 契约执行器扩展：
 * 把 {@code workflow.post.dispatch / workflow.post.status} 委派给
 * {@link CapabilityRegistry} 中已注册的 W4 能力处理器（{@link WaCapabilityHandler}），
 * 与工作台能力入口共用同一套 SQL、租户隔离与输出口径（含 dataReady / notice / sourceRefs）。
 *
 * <p>本类不写 SQL、不改业务表、不吞异常、不伪造成功；租户上下文与当前登录租户不一致时直接拒绝。
 * 仅新增本扩展 Bean，不修改 {@code OaActionGatewayImpl} 等既有文件（网关 switch 未命中后统一遍历扩展）。
 */
@Component
public class WorkflowPostActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "workflow.post.dispatch", "workflow.post.status");

    private final ObjectProvider<CapabilityRegistry> registry;

    public WorkflowPostActionExtension(ObjectProvider<CapabilityRegistry> registry) {
        this.registry = registry;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        if (!supports(actionCode)) {
            throw new IllegalArgumentException("[WORKFLOW_POST_UNSUPPORTED_ACTION] 未支持的流程审批后执行 action: "
                    + actionCode);
        }
        // 请求租户缺失或与当前登录租户不一致一律拒绝，避免借入参越租户读写
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "WorkflowPostActionExtension");
        if (userId == null) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        CapabilityRegistry target = registry == null ? null : registry.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[WORKFLOW_POST_REGISTRY_UNAVAILABLE] 能力注册表未装配，"
                    + "无法执行审批后执行能力");
        }
        WaCapabilityHandler handler = target.find(actionCode);
        if (handler == null) {
            throw new IllegalStateException("[WORKFLOW_POST_HANDLER_UNAVAILABLE] 审批后执行能力未注册: "
                    + actionCode);
        }
        CapabilityContext ctx = new CapabilityContext(tenant, userId, null, isAdminQuietly(),
                "action-gateway", null, null, null);
        Map<String, Object> result = handler.execute(ctx, args == null ? Map.of() : args);
        return result == null ? new LinkedHashMap<>() : result;
    }

    private static boolean isAdminQuietly() {
        try {
            return LoginHelper.isAdmin();
        } catch (Exception | LinkageError e) {
            return false;
        }
    }
}
