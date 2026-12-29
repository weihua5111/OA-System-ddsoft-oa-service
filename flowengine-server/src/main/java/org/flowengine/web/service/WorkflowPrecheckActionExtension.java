package org.flowengine.web.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.infrastructure.capability.CapabilityRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * {@code workflow.precheck} 动作网关扩展（W2）：租户/身份校验后委派
 * {@link org.flowengine.workai.infrastructure.capability.handlers.WorkflowPrecheckCapability}。
 *
 * <p>与 {@link WorkflowReadActionExtension} 同一套闸门口径：请求租户与当前登录租户不一致直接拒绝，
 * 注册表/处理器缺失快速失败，不吞异常、不伪造结果。本类只认领 workflow.precheck 一个动作码。
 */
@Component
public class WorkflowPrecheckActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of("workflow.precheck");

    private final ObjectProvider<CapabilityRegistry> registry;

    public WorkflowPrecheckActionExtension(ObjectProvider<CapabilityRegistry> registry) {
        this.registry = registry;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args,
                                      String tenantId, Long userId) {
        if (!supports(actionCode)) {
            throw new IllegalArgumentException(
                    "[WORKFLOW_PRECHECK_UNSUPPORTED_ACTION] 未支持的流程预审 action: " + actionCode);
        }
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "WorkflowPrecheckActionExtension");
        if (userId == null) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        CapabilityRegistry target = registry == null ? null : registry.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException(
                    "[WORKFLOW_PRECHECK_REGISTRY_UNAVAILABLE] 能力注册表未装配，无法执行流程预审能力");
        }
        WaCapabilityHandler handler = target.find(actionCode);
        if (handler == null) {
            throw new IllegalStateException(
                    "[WORKFLOW_PRECHECK_HANDLER_UNAVAILABLE] 流程预审能力未注册: " + actionCode);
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
