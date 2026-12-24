package org.flowengine.system.service;
import java.time.LocalDateTime; import java.util.List; import java.util.Map;
public interface UiSchemaActionPort {
    Map<String,Object> validateSchema(Map<String,Object> schema); Map<String,Object> generate(String intent,String taskType);
    Map<String,Object> save(String name,Map<String,Object> schema,boolean publish); Map<String,Object> update(Long viewId,Map<String,Object> schema,boolean publish);
    Map<String,Object> pin(Long viewId); Map<String,Object> share(Long viewId,Map<String,Object> acl,LocalDateTime expiresAt);
    Map<String,Object> revokeShare(Long viewId); Map<String,Object> resolveShared(String token); List<Map<String,Object>> views();
}
