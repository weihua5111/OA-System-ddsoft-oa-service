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

/**
 * 流程智能发起（W1）{@code workflow.form.prefill} Action 契约执行器扩展。
 *
 * <p>与 {@link WorkflowReadActionExtension} 同形态：请求租户与当前登录租户不一致直接拒绝，
 * 校验当前员工身份后委派给 {@link CapabilityRegistry} 中已注册的
 * {@code WorkflowFormPrefillCapability}（同一套租户过滤、只读查询与输出口径）。
 *
 * <p>本类不写 SQL、不改业务表、不吞异常、不伪造成功；QUERY 动作经 {@code /action/invoke} 走通。
 */
@Component
public class WorkflowFormPrefillActionExtension implements ActionExecutorExtension {

    private static final String ACTION_CODE = "workflow.form.prefill";

    private final ObjectProvider<CapabilityRegistry> registry;

    public WorkflowFormPrefillActionExtension(ObjectProvider<CapabilityRegistry> registry) {
        this.registry = registry;
    }

    @Override
    public boolean supports(String actionCode) {
        return ACTION_CODE.equals(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        if (!supports(actionCode)) {
            throw new IllegalArgumentException("[WORKFLOW_FORM_PREFILL_UNSUPPORTED_ACTION] 未支持的流程智能发起 action: " + actionCode);
        }
        // 请求租户缺失或与当前登录租户不一致一律拒绝，避免借入参越租户读取流程定义
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "WorkflowFormPrefillActionExtension");
        if (userId == null) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        CapabilityRegistry target = registry == null ? null : registry.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[WORKFLOW_FORM_PREFILL_REGISTRY_UNAVAILABLE] 能力注册表未装配，无法执行智能发起预填能力");
        }
        WaCapabilityHandler handler = target.find(ACTION_CODE);
        if (handler == null) {
            throw new IllegalStateException("[WORKFLOW_FORM_PREFILL_HANDLER_UNAVAILABLE] 智能发起预填能力未注册: " + ACTION_CODE);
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
