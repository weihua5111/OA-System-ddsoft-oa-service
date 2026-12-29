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
 * {@code workflow.task.brief} 动作网关扩展（W2）：租户/身份校验后委派
 * {@link org.flowengine.workai.infrastructure.capability.handlers.WorkflowTaskBriefCapability}。
 *
 * <p>任务级权限（办理人/发起人/管理员）在能力处理器内按真实表数据判定；本扩展只负责网关层
 * 租户隔离、员工身份与注册表委派。本类只认领 workflow.task.brief 一个动作码。
 */
@Component
public class WorkflowTaskBriefActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of("workflow.task.brief");

    private final ObjectProvider<CapabilityRegistry> registry;

    public WorkflowTaskBriefActionExtension(ObjectProvider<CapabilityRegistry> registry) {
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
                    "[WORKFLOW_TASK_BRIEF_UNSUPPORTED_ACTION] 未支持的审批摘要 action: " + actionCode);
        }
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "WorkflowTaskBriefActionExtension");
        if (userId == null) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        CapabilityRegistry target = registry == null ? null : registry.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException(
                    "[WORKFLOW_TASK_BRIEF_REGISTRY_UNAVAILABLE] 能力注册表未装配，无法执行审批摘要能力");
        }
        WaCapabilityHandler handler = target.find(actionCode);
        if (handler == null) {
            throw new IllegalStateException(
                    "[WORKFLOW_TASK_BRIEF_HANDLER_UNAVAILABLE] 审批摘要能力未注册: " + actionCode);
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
