package org.flowengine.studio.application.ai.dataproxy;

import java.util.Map;

/**
 * 20261227-chenweihua STUDIO-AI-12：数据源代理内层 Action 调用窄端口。
 * <p>
 * 默认实现 {@link GatewayStudioDataSourceActionInvoker} 复用既有 Action 网关（ActionGatewayActionPort），
 * 使只读/受治理写 Action 的 Schema、Policy、风险、HITL 确认、幂等与审计由网关统一强制，
 * 绝不绕过网关直连领域服务。
 */
public interface StudioDataSourceActionInvoker {

    /**
     * 经 Action 网关调用白名单 Action。
     *
     * @param actionCode  Action 编码（已通过生成协议白名单校验）
     * @param args        入参（非 null）
     * @param requestKey  幂等键
     * @param confirmCode HITL 确认码；null 表示未确认（受治理写动作将由网关返回 PENDING_CONFIRMATION）
     * @return 网关回执（status/invocationId/result/hitlId/confirmCode/message 等）
     */
    Map<String, Object> invoke(String actionCode, Map<String, Object> args, String requestKey, String confirmCode);
}
