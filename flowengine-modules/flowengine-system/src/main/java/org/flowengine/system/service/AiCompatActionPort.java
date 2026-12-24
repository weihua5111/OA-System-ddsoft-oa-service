package org.flowengine.system.service;
import java.util.List; import java.util.Map;
public interface AiCompatActionPort {
    List<Map<String,Object>> features(); Map<String,Object> regression(); Map<String,Object> routeLegacy(String feature,String correlationId);
}
