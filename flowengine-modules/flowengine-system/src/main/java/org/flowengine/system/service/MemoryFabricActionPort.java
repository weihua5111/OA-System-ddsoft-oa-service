package org.flowengine.system.service;
import java.util.List; import java.util.Map;
public interface MemoryFabricActionPort {
    Map<String, Object> write(Map<String, Object> body);
    List<Map<String, Object>> search(String memoryType, String subjectId, String query, Integer limit);
    Map<String, Object> delete(Long memoryId);
    List<Map<String, Object>> audit(Long memoryId);
    Map<String, Object> contextGraph(String subjectId, String query, Integer budgetTokens);
}
