package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.LinkedHashMap;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 流程域写能力（20261227-chenweihua）：经 OaActionGateway 调用流程领域服务，全部声明 WRITE 走审批。 */
@Configuration
public class OaWorkflowWriteCapabilities {

    private static final String START_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"procId\":{\"type\":\"string\",\"description\":\"流程定义ID或模型ID（与procKey二选一）\"},"
            + "\"procKey\":{\"type\":\"string\",\"description\":\"流程定义Key（与procId二选一）\"},"
            + "\"title\":{\"type\":\"string\",\"description\":\"申请标题，不超过200字\"},"
            + "\"businessType\":{\"type\":\"string\",\"description\":\"业务类型，可空\"},"
            + "\"variables\":{\"type\":\"object\",\"description\":\"流程变量键值对，可空\"}},"
            + "\"required\":[\"title\"],\"additionalProperties\":false}";

    private static final String APPROVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"taskId\":{\"type\":\"string\",\"description\":\"待办任务ID\"},"
            + "\"opinion\":{\"type\":\"string\",\"description\":\"审批意见，不超过500字\"},"
            + "\"variables\":{\"type\":\"object\",\"description\":\"提交时附加流程变量，可空\"}},"
            + "\"required\":[\"taskId\"],\"additionalProperties\":false}";

    private static final String OPINION_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"taskId\":{\"type\":\"string\",\"description\":\"待办任务ID\"},"
            + "\"opinion\":{\"type\":\"string\",\"description\":\"审批意见，不超过500字\"}},"
            + "\"required\":[\"taskId\"],\"additionalProperties\":false}";

    private static final String WITHDRAW_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"instId\":{\"type\":\"string\",\"description\":\"流程实例ID\"},"
            + "\"opinion\":{\"type\":\"string\",\"description\":\"撤回原因，不超过500字\"}},"
            + "\"required\":[\"instId\"],\"additionalProperties\":false}";

    private static final String TRANSFER_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"taskId\":{\"type\":\"string\",\"description\":\"待办任务ID\"},"
            + "\"targetUserId\":{\"type\":\"string\",\"description\":\"转办目标员工ID\"}},"
            + "\"required\":[\"taskId\",\"targetUserId\"],\"additionalProperties\":false}";

    @Bean
    WaCapabilityHandler workflowInstanceStart(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("workflow.instance.start", "发起流程",
                "以当前员工身份发起一个已发布流程（写操作，需要审批）",
                "流程", "WRITE", START_SCHEMA, (ctx, args) -> {
                    OaCapabilitySupport.requireTenant(ctx);
                    OaActionGateway gateway = requireGateway(gateways);
                    String procId = OaCapabilitySupport.str(args, "procId", false, 80);
                    String procKey = OaCapabilitySupport.str(args, "procKey", false, 80);
                    if (procId.isEmpty() && procKey.isEmpty()) {
                        throw new IllegalArgumentException("procId 与 procKey 至少填写一个");
                    }
                    String title = OaCapabilitySupport.str(args, "title", true, 200);
                    String businessType = OaCapabilitySupport.str(args, "businessType", false, 64);
                    return gateway.startWorkflow(ctx.userId(), procId, procKey, title, businessType, variables(args));
                });
    }

    @Bean
    WaCapabilityHandler workflowTaskApprove(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("workflow.task.approve", "审批通过",
                "以当前员工身份审批通过指定待办任务（写操作，需要审批）",
                "流程", "WRITE", APPROVE_SCHEMA, (ctx, args) -> {
                    OaCapabilitySupport.requireTenant(ctx);
                    OaActionGateway gateway = requireGateway(gateways);
                    String taskId = OaCapabilitySupport.str(args, "taskId", true, 64);
                    String opinion = OaCapabilitySupport.str(args, "opinion", false, 500);
                    return gateway.approveTask(ctx.userId(), taskId, opinion, variables(args));
                });
    }

    @Bean
    WaCapabilityHandler workflowTaskReject(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("workflow.task.reject", "审批驳回",
                "以当前员工身份驳回指定待办任务（写操作，需要审批）",
                "流程", "WRITE", OPINION_SCHEMA, (ctx, args) -> {
                    OaCapabilitySupport.requireTenant(ctx);
                    OaActionGateway gateway = requireGateway(gateways);
                    String taskId = OaCapabilitySupport.str(args, "taskId", true, 64);
                    String opinion = OaCapabilitySupport.str(args, "opinion", false, 500);
                    return gateway.rejectTask(ctx.userId(), taskId, opinion);
                });
    }

    @Bean
    WaCapabilityHandler workflowInstanceWithdraw(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("workflow.instance.withdraw", "撤回流程",
                "以当前员工身份撤回本人发起的流程实例（写操作，需要审批）",
                "流程", "WRITE", WITHDRAW_SCHEMA, (ctx, args) -> {
                    OaCapabilitySupport.requireTenant(ctx);
                    OaActionGateway gateway = requireGateway(gateways);
                    String instId = OaCapabilitySupport.str(args, "instId", true, 64);
                    String opinion = OaCapabilitySupport.str(args, "opinion", false, 500);
                    return gateway.withdrawProcess(ctx.userId(), instId, opinion);
                });
    }

    @Bean
    WaCapabilityHandler workflowTaskTransfer(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("workflow.task.transfer", "转办任务",
                "以当前员工身份将指定待办任务转办给其他员工（写操作，需要审批）",
                "流程", "WRITE", TRANSFER_SCHEMA, (ctx, args) -> {
                    OaCapabilitySupport.requireTenant(ctx);
                    OaActionGateway gateway = requireGateway(gateways);
                    String taskId = OaCapabilitySupport.str(args, "taskId", true, 64);
                    String targetUserId = OaCapabilitySupport.str(args, "targetUserId", true, 40);
                    if (!targetUserId.matches("\\d{1,20}")) {
                        throw new IllegalArgumentException("targetUserId 必须是数字员工ID");
                    }
                    return gateway.transferTask(ctx.userId(), taskId, targetUserId);
                });
    }

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("流程写操作网关未装配，请确认部署在 server 模块");
        }
        return gateway;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> variables(Map<String, Object> args) {
        Object value = args == null ? null : args.get("variables");
        if (value == null) {
            return new LinkedHashMap<>();
        }
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("variables 必须是对象");
        }
        if (map.size() > 50) {
            throw new IllegalArgumentException("variables 最多 50 个键");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String key = String.valueOf(entry.getKey()).trim();
            if (key.isEmpty() || key.length() > 64) {
                throw new IllegalArgumentException("variables 键名长度应为 1-64");
            }
            out.put(key, entry.getValue());
        }
        return out;
    }
}