package org.flowengine.workai.domain.port;

import java.util.Map;

/**
 * Agent Run 服务端确认/审批记录校验端口（后端 4.0 规范 §9.2）：
 * Action Gateway 对 Agent Run 渠道写动作执行前，必须校验 fe_ai_approval 中存在与本次调用一致的
 * 服务端确认（CONFIRMED）或已通过审批（APPROVED/EXECUTING/SUCCESS）记录；仅靠请求体布尔值无效。
 */
public interface WaRunConfirmationPort {

    /**
     * 是否存在可执行的服务端确认记录：同租户 + runCode + stepId + proposalId + idempotencyKey +
     * tool_code = actionCode，状态属于 CONFIRMED/APPROVED/EXECUTING/SUCCESS，且固化参数与实际调用 args 一致。
     * 端口未装配或实现异常时调用方必须 fail-closed 拒绝执行。
     */
    boolean isConfirmed(String tenantId, String runCode, String stepId, String proposalId,
                        String idempotencyKey, String actionCode, Map<String, Object> args);
}
