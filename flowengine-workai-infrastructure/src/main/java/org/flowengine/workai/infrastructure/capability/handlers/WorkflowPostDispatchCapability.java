package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.stereotype.Component;

/**
 * {@code workflow.post.dispatch} —— 审批后执行消费者（W4，COMMAND / WRITE）。
 *
 * <p>幂等消费已完结流程实例，派生台账摘要 / 合同草稿 / 待投递通知登记 / 退回说明并写入
 * {@code fe_wf_post_action}；只写该新表，不修改 {@code fe_wf_task}、{@code fe_wf_process_instance}。
 * 输出字段对齐契约 §2.7：dispatched / skipped / items / dataReady / notice? / sourceRefs。
 */
@Component
public class WorkflowPostDispatchCapability implements WaCapabilityHandler {

    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"instanceId\":{\"type\":\"string\",\"maxLength\":64,\"description\":\"流程实例ID，可选；"
            + "与 taskId 同时省略时按 limit 扫描当前租户最近完结实例\"},"
            + "\"taskId\":{\"type\":\"string\",\"maxLength\":64,\"description\":\"流程任务ID，可选；"
            + "按任务反查所属实例\"},"
            + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":50,\"default\":20,"
            + "\"description\":\"扫描最近完结实例上限，默认20，最大50\"}"
            + "},\"additionalProperties\":false}";

    private final WorkflowPostApprovalService service;

    public WorkflowPostDispatchCapability(WorkflowPostApprovalService service) {
        this.service = service;
    }

    @Override
    public String code() {
        return "workflow.post.dispatch";
    }

    @Override
    public String name() {
        return "审批后执行消费";
    }

    @Override
    public String description() {
        return "幂等消费已审批通过/驳回/中止的流程实例，登记台账摘要、合同草稿、待投递通知与退回说明到执行账本";
    }

    @Override
    public String category() {
        return "流程";
    }

    @Override
    public String sideEffect() {
        return "WRITE";
    }

    @Override
    public String parametersSchema() {
        return SCHEMA;
    }

    @Override
    public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
        // 租户 fail-closed（与 WorkflowAutoApproveCapability 入口同一口径）：
        // requireTenant 仅拒绝空白租户；非数字租户会被 tenantIdNumeric 兜底为 -1，
        // 必须再显式拦截，避免以 tenant_id=-1 查询并向 fe_wf_post_action 写入脏行。
        OaCapabilitySupport.requireTenant(ctx);
        long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);
        if (tenantNum < 0L) {
            throw new IllegalArgumentException("租户上下文非法：tenantId 必须为数字租户ID，"
                    + "拒绝以兜底租户 -1 执行 workflow.post.dispatch: " + ctx.tenantId());
        }
        int limit = OaCapabilitySupport.intArg(args, "limit", 20, 1, 50);
        String instanceId = OaCapabilitySupport.str(args, "instanceId", false, 64);
        String taskId = OaCapabilitySupport.str(args, "taskId", false, 64);
        return service.dispatch(tenantNum, emptyToNull(instanceId), emptyToNull(taskId), limit);
    }

    private static String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
