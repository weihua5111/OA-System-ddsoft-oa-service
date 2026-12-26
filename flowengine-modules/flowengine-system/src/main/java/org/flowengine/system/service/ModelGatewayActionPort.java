package org.flowengine.system.service;
import java.util.List; import java.util.Map;
public interface ModelGatewayActionPort {
    Map<String,Object> registerEndpoint(Map<String,Object> body); List<Map<String,Object>> endpoints();
    Map<String,Object> route(String capability, boolean sensitiveData, String requiredRegion);
    Map<String,Object> invoke(Map<String,Object> body); Map<String,Object> usageSummary(String agentCode, Long taskId);
    /** 受信任的域内 Agent 调用：沿用同一路由/配额/成本/审计管线，但只需业务入口权限，不要求模型配置编辑权。 */
    default Map<String,Object> invokeForAgent(Map<String,Object> body) {
        throw new UnsupportedOperationException("[MODEL_AGENT_INVOKE_UNSUPPORTED] 当前模型网关不支持域内 Agent 调用");
    }
    /** GS-02 WP-2：按 correlationId 只读回放模型决策留痕（不重调上游模型）。 */
    Map<String,Object> replayDecision(String correlationId);
}
