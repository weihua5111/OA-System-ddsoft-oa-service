package org.flowengine.system.service;
import java.util.List; import java.util.Map;
public interface AiCompatActionPort {
    List<Map<String,Object>> features(); Map<String,Object> regression(); Map<String,Object> routeLegacy(String feature,String correlationId);
    /** 带 payload 的委派：payload.execute=true 时才真实执行内核动作（需配置写权限），默认 dry-run。 */
    default Map<String,Object> routeLegacy(String feature, String correlationId, Map<String,Object> payload) {
        return routeLegacy(feature, correlationId);
    }
}
