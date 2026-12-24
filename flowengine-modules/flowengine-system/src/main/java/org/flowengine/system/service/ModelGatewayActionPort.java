package org.flowengine.system.service;
import java.util.List; import java.util.Map;
public interface ModelGatewayActionPort {
    Map<String,Object> registerEndpoint(Map<String,Object> body); List<Map<String,Object>> endpoints();
    Map<String,Object> route(String capability, boolean sensitiveData, String requiredRegion);
    Map<String,Object> invoke(Map<String,Object> body); Map<String,Object> usageSummary(String agentCode, Long taskId);
}
