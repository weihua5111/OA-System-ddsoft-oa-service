package org.flowengine.system.service;
import java.util.List;
import java.util.Map;
public interface AgentMeshActionPort {
    Map<String, Object> registerAgent(Map<String, Object> body);
    List<Map<String, Object>> discover(String capability, String action);
    Map<String, Object> startCollab(String scenario, String goal, String initiator);
    Map<String, Object> getCollab(Long collabId);
    List<Map<String, Object>> listCollabs(String scenario);
    Map<String, Object> handoff(Long collabId, Map<String, Object> body);
    Map<String, Object> updateBlackboard(Long collabId, Map<String, Object> body);
}
