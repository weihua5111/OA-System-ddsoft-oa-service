package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.stereotype.Component;

/**
 * {@code workflow.post.status} —— 审批后执行台账查询（W4，QUERY / READ）。
 *
 * <p>按 instanceId 或 limit 只读查询 {@code fe_wf_post_action}（tenant 隔离），
 * 输出字段对齐契约 §2.8：count / items / dataReady / notice? / sourceRefs；
 * 无记录时 dataReady=false 且 notice 非空，不编造执行结果。
 */
@Component
public class WorkflowPostStatusCapability implements WaCapabilityHandler {

    private static final String SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"instanceId\":{\"type\":\"string\",\"maxLength\":64,\"description\":\"流程实例ID，可选；"
            + "省略时按 limit 返回当前租户最近台账记录\"},"
            + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":50,\"default\":20,"
            + "\"description\":\"最多返回条数，默认20，最大50\"}"
            + "},\"additionalProperties\":false}";

    private final WorkflowPostApprovalService service;

    public WorkflowPostStatusCapability(WorkflowPostApprovalService service) {
        this.service = service;
    }

    @Override
    public String code() {
        return "workflow.post.status";
    }

    @Override
    public String name() {
        return "审批后执行台账";
    }

    @Override
    public String description() {
        return "查询审批后下游执行项账本（台账摘要/合同草稿/通知登记/退回说明的状态、重试次数与明细）";
    }

    @Override
    public String category() {
        return "流程";
    }

    @Override
    public String sideEffect() {
        return "READ";
    }

    @Override
    public String parametersSchema() {
        return SCHEMA;
    }

    @Override
    public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
        // 租户 fail-closed（与 WorkflowAutoApproveCapability 入口同一口径）：
        // requireTenant 仅拒绝空白租户；非数字租户会被 tenantIdNumeric 兜底为 -1，
        // 必须再显式拦截，避免以 tenant_id=-1 查询 fe_wf_post_action 造成跨租户/脏数据读取。
        OaCapabilitySupport.requireTenant(ctx);
        long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);
        if (tenantNum < 0L) {
            throw new IllegalArgumentException("租户上下文非法：tenantId 必须为数字租户ID，"
                    + "拒绝以兜底租户 -1 执行 workflow.post.status: " + ctx.tenantId());
        }
        int limit = OaCapabilitySupport.intArg(args, "limit", 20, 1, 50);
        String instanceId = OaCapabilitySupport.str(args, "instanceId", false, 64);
        return service.status(tenantNum, instanceId == null || instanceId.isBlank() ? null : instanceId.trim(),
                limit);
    }
}
