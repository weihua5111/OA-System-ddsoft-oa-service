package org.flowengine.system.service;
import java.util.List;
import java.util.Map;
public interface DigitalEmployeeActionPort {
    Map<String, Object> register(Map<String, Object> body);
    List<Map<String, Object>> catalog();
    Map<String, Object> get(String code);
    Map<String, Object> transition(String code, String action);
    Map<String, Object> upgrade(String code, Map<String, Object> body);
    Map<String, Object> rollback(String code);
    Map<String, Object> checkPermission(String code, String permission);
    Map<String, Object> bootstrapRoster();
    Map<String, Object> kpi(String code);
}
