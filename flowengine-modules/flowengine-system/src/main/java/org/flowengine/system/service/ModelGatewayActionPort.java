package org.flowengine.system.service;

import org.flowengine.system.integration.ModelGatewayInvocationPort;

import java.util.List;
import java.util.Map;

public interface ModelGatewayActionPort {
    Map<String, Object> registerEndpoint(Map<String, Object> body);

    List<Map<String, Object>> endpoints();

    Map<String, Object> route(String capability, boolean sensitiveData, String requiredRegion);

    Map<String, Object> invoke(Map<String, Object> body);

    Map<String, Object> usageSummary(String agentCode, Long taskId);

    /** 受信任的域内 Agent 调用：沿用同一路由/配额/成本/审计管线，但只需业务入口权限，不要求模型配置编辑权。 */
    default Map<String, Object> invokeForAgent(Map<String, Object> body) {
        throw new UnsupportedOperationException("[MODEL_AGENT_INVOKE_UNSUPPORTED] 当前模型网关不支持域内 Agent 调用");
    }

    /**
     * 20261227-chenweihua（STUDIO-AI-07）：对话式调用（messages / system / images / responseFormat /
     * tools / stream / timeoutMs），沿用同一路由/配额/熔断/成本/审计管线并回调流式事件。
     */
    default Map<String, Object> invokeConversation(Map<String, Object> body,
                                                   ModelGatewayInvocationPort.StreamListener listener) {
        return invoke(body);
    }

    /** 20261227-chenweihua：域内业务（如 Studio）对话式调用入口，按业务入口权限校验。 */
    default Map<String, Object> invokeConversationForAgent(Map<String, Object> body,
                                                           ModelGatewayInvocationPort.StreamListener listener) {
        return invokeForAgent(body);
    }

    /**
     * 20261227-chenweihua：平台可用模型目录（仅 ACTIVE 端点、不含密钥/密钥引用），
     * 供 Studio 旧 provider 接口只读兼容映射平台模型。
     */
    default List<Map<String, Object>> availableModels() {
        return List.of();
    }

    /** GS-02 WP-2：按 correlationId 只读回放模型决策留痕（不重调上游模型）。 */
    Map<String, Object> replayDecision(String correlationId);
}
