package org.flowengine.web.service;

import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.flowengine.workai.infrastructure.capability.CapabilityRegistry;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowAutoApproveCapability;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowAutoApproveRollbackCapability;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * W3 风险动态路由 + 低风险直通 Action 网关扩展（契约 §2.4/§2.5/§2.6，文件边界 §4，实现形态 §5.2）。
 *
 * <p>职责：
 * <ul>
 *   <li>{@link #supports(String)} 精确匹配三个 W3 actionCode，不影响任何既有 L3 动作；</li>
 *   <li>参照 {@link WorkflowReadActionExtension} 做请求租户一致性与当前员工校验，构造
 *       {@link CapabilityContext}，并统一经 {@link CapabilityRegistry#find(String)} 委派 Handler
 *       （查库/评估/记录表读写均在 workai-infrastructure 层）；</li>
 *   <li>apply 的真正审批由本扩展经既有审批领域服务 {@link OaActionGateway#approveTask} 执行一次，
 *       审批人取系统账号 {@code 0}（{@link WorkflowAutoApproveCapability#SYSTEM_APPROVER_UID}），
 *       审批意见由 Handler 写入 policyVersion + recordId；审批与记录表写入在同一编程式事务内，
 *       审批抛错则记录写入回滚，不伪造 AUTO_APPROVED；</li>
 *   <li>rollback 不伪造撤销：现有领域服务无“撤销已办结任务”能力，由 Handler 登记
 *       ROLLED_BACK_RECORDED 并提示经典页人工复核。</li>
 * </ul>
 *
 * <p>模块依赖：本类位于 flowengine-server，可同时依赖 flowengine-workai-infrastructure（Handler/Registry）
 * 与 flowengine-workai-domain（{@link OaActionGateway} 端口，server 内有实现 Bean），
 * <b>未新增/修改任何 pom 依赖</b>。
 */
@Component
public class WorkflowRiskActionExtension implements ActionExecutorExtension {

    public static final String ACTION_ROUTE_EVALUATE = "workflow.route.evaluate";
    public static final String ACTION_AUTO_APPROVE_APPLY = "workflow.autoapprove.apply";
    public static final String ACTION_AUTO_APPROVE_ROLLBACK = "workflow.autoapprove.rollback";

    private static final Set<String> SUPPORTED = Set.of(
            ACTION_ROUTE_EVALUATE, ACTION_AUTO_APPROVE_APPLY, ACTION_AUTO_APPROVE_ROLLBACK);

    private final ObjectProvider<CapabilityRegistry> registryProvider;
    private final ObjectProvider<OaActionGateway> gateways;
    private final ObjectProvider<PlatformTransactionManager> transactionManagers;

    public WorkflowRiskActionExtension(ObjectProvider<CapabilityRegistry> registryProvider,
                                       ObjectProvider<OaActionGateway> gateways,
                                       ObjectProvider<PlatformTransactionManager> transactionManagers) {
        this.registryProvider = registryProvider;
        this.gateways = gateways;
        this.transactionManagers = transactionManagers;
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
                    "[WORKFLOW_RISK_UNSUPPORTED_ACTION] 未支持的流程风险 Action: " + actionCode);
        }
        // 请求租户缺失或与当前登录租户不一致一律拒绝，避免借入参越租户读写
        String tenant = TenantIsolationGuard.requireTenantForRequest(tenantId, "WorkflowRiskActionExtension");
        if (userId == null) {
            throw new IllegalArgumentException("缺少当前员工身份");
        }
        CapabilityContext ctx = new CapabilityContext(tenant, userId, null, isAdminQuietly(),
                "action-gateway", null, null, null);
        Map<String, Object> a = args == null ? Map.of() : args;

        CapabilityRegistry registry = registryProvider == null ? null : registryProvider.getIfAvailable();
        if (registry == null) {
            throw new IllegalStateException(
                    "[WORKFLOW_RISK_REGISTRY_UNAVAILABLE] 能力注册表未装配，无法执行: " + actionCode);
        }
        WaCapabilityHandler handler = registry.find(actionCode);
        if (handler == null) {
            throw new IllegalStateException(
                    "[WORKFLOW_RISK_HANDLER_UNAVAILABLE] 流程风险能力未注册: " + actionCode);
        }

        return switch (actionCode) {
            case ACTION_ROUTE_EVALUATE -> handler.execute(ctx, a);
            case ACTION_AUTO_APPROVE_APPLY -> TenantHelper.dynamic(tenant,
                    () -> inTransaction(() -> asApplyHandler(handler)
                            .apply(ctx, a, this::approveViaGateway)));
            case ACTION_AUTO_APPROVE_ROLLBACK -> TenantHelper.dynamic(tenant,
                    () -> inTransaction(() -> asRollbackHandler(handler).execute(ctx, a)));
            default -> throw new IllegalArgumentException(
                    "[WORKFLOW_RISK_UNSUPPORTED_ACTION] 未支持的流程风险 Action: " + actionCode);
        };
    }

    private static WorkflowAutoApproveCapability asApplyHandler(WaCapabilityHandler handler) {
        if (handler instanceof WorkflowAutoApproveCapability apply) {
            return apply;
        }
        throw new IllegalStateException(
                "[WORKFLOW_RISK_HANDLER_TYPE_MISMATCH] workflow.autoapprove.apply 处理器类型不匹配: "
                        + handler.getClass().getName());
    }

    private static WorkflowAutoApproveRollbackCapability asRollbackHandler(WaCapabilityHandler handler) {
        if (handler instanceof WorkflowAutoApproveRollbackCapability rollback) {
            return rollback;
        }
        throw new IllegalStateException(
                "[WORKFLOW_RISK_HANDLER_TYPE_MISMATCH] workflow.autoapprove.rollback 处理器类型不匹配: "
                        + handler.getClass().getName());
    }

    /**
     * 经既有审批网关执行一次系统账号审批。
     *
     * <p>注入依据：{@link OaActionGateway} 是 workai-domain 定义的写操作端口，
     * 由 flowengine-server 的 {@code OaActionGatewayImpl} 实现（其 {@code approveTask}
     * 与 {@code workflow.task.approve} 走同一 {@code TaskApplicationService.completeTask} 领域服务）。
     */
    private Map<String, Object> approveViaGateway(Long systemUid, String taskId, String opinion) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("[WORKFLOW_RISK_GATEWAY_UNAVAILABLE] "
                    + "流程审批网关 OaActionGateway 未装配，无法执行自动直通审批: " + taskId);
        }
        Long uid = systemUid == null ? WorkflowAutoApproveCapability.SYSTEM_APPROVER_UID : systemUid;
        return gateway.approveTask(uid, taskId, opinion, null);
    }

    /**
     * 编程式事务：记录表写入与领域审批在同一事务边界内（审批服务自身 @Transactional 默认 REQUIRED 加入）。
     * 容器未提供事务管理器时（如纯单测切片）退化为直接执行，不伪造事务保证。
     */
    private Map<String, Object> inTransaction(Supplier<Map<String, Object>> work) {
        PlatformTransactionManager txManager = transactionManagers == null ? null
                : transactionManagers.getIfAvailable();
        if (txManager == null) {
            return work.get();
        }
        return new TransactionTemplate(txManager).execute(status -> work.get());
    }

    private static boolean isAdminQuietly() {
        try {
            return LoginHelper.isAdmin();
        } catch (Exception | LinkageError e) {
            return false;
        }
    }

    /** 供测试/诊断读取支持集合的不可变副本。 */
    static Set<String> supportedCodes() {
        return Set.copyOf(SUPPORTED);
    }
}
