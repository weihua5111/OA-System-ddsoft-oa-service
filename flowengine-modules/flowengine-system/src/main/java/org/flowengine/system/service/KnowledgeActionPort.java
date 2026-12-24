package org.flowengine.system.service;
import java.util.List; import java.util.Map;
public interface KnowledgeActionPort {
    Map<String,Object> upload(Map<String,Object> body); Map<String,Object> update(Long docId, Map<String,Object> body);
    Map<String,Object> review(Long docId, boolean approve); Map<String,Object> publish(Long docId);
    Map<String,Object> rollback(Long docId, Integer toVersion); List<Map<String,Object>> documents(String status);
    Map<String,Object> search(String query, Integer limit); Map<String,Object> ask(String query);
    Map<String,Object> cacheStats(); Map<String,Object> injectionCheck(String text);
}
